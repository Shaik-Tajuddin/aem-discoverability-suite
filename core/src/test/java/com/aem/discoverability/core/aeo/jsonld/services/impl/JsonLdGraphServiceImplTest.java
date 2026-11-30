package com.aem.discoverability.core.aeo.jsonld.services.impl;

import com.aem.discoverability.core.aeo.jsonld.serialization.JsonLdSafeJson;
import com.aem.discoverability.core.aeo.jsonld.services.impl.JsonLdGraphServiceImpl;
import com.aem.discoverability.core.seo.sitemap.api.ResolvedConfiguration;
import com.aem.discoverability.core.seo.sitemap.services.impl.CanonicalUrlServiceImpl;
import com.aem.discoverability.core.seo.robots.services.impl.DomainPolicyImpl;
import com.aem.discoverability.core.testcontext.TestDomainPolicy;
import com.aem.discoverability.core.seo.sitemap.services.impl.PageEligibilityServiceImpl;
import com.aem.discoverability.core.testcontext.AppAemContext;
import com.day.cq.wcm.api.Page;
import io.wcm.testing.mock.aem.junit5.AemContext;
import io.wcm.testing.mock.aem.junit5.AemContextExtension;
import java.lang.reflect.Field;
import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(value={AemContextExtension.class})
class JsonLdGraphServiceImplTest {
    private final AemContext context = AppAemContext.newAemContext();
    private JsonLdGraphServiceImpl service;
    private ResolvedConfiguration config;

    JsonLdGraphServiceImplTest() {
    }

    @BeforeEach
    void setUp() throws Exception {
        DomainPolicyImpl domainPolicy = TestDomainPolicy.create();
        CanonicalUrlServiceImpl canonicalUrlService = new CanonicalUrlServiceImpl();
        JsonLdGraphServiceImplTest.set(canonicalUrlService, "domainPolicy", domainPolicy);
        PageEligibilityServiceImpl eligibility = new PageEligibilityServiceImpl();
        JsonLdGraphServiceImplTest.set(eligibility, "canonicalUrlService", canonicalUrlService);
        this.service = new JsonLdGraphServiceImpl();
        JsonLdGraphServiceImplTest.set(this.service, "pageEligibilityService", eligibility);
        JsonLdGraphServiceImplTest.set(this.service, "canonicalUrlService", canonicalUrlService);
        JsonLdGraphServiceImplTest.set(this.service, "domainPolicy", domainPolicy);
        this.config = ResolvedConfiguration.builder().projectRoot("/content/site").enabled(true).jsonLdEnabled(true).jsonLdOrganizationName("Example Company").jsonLdWebsiteName("Example Site").jsonLdAutoWebPage(true).jsonLdAutoBreadcrumb(true).jsonLdIncludeOrganization(true).jsonLdIncludeWebSite(true).build();
    }

    @Test
    void buildsGraphWithDefaultsAndArticle() {
        Page page = this.context.create().page("/content/site/news/story", "story", "Example Story");
        this.context.create().resource(page.getPath() + "/jcr:content/root/jsonld", new Object[]{"sling:resourceType", "discoverability/components/jsonld", "schemaType", "Article", "headline", "Example Story", "description", "A factual summary.", "authorName", "Ada Example"});
        Optional json = this.service.buildJson(page, this.config);
        Assertions.assertTrue((boolean)json.isPresent());
        String body = (String)json.get();
        Assertions.assertTrue((boolean)body.contains("\"@context\":\"https://schema.org\""));
        Assertions.assertTrue((boolean)body.contains("\"@type\":\"Article\""));
        Assertions.assertTrue((boolean)body.contains("\"headline\":\"Example Story\""));
        Assertions.assertTrue((boolean)body.contains("\"@type\":\"WebPage\""));
        Assertions.assertTrue((boolean)body.contains("\"@type\":\"BreadcrumbList\""));
        Assertions.assertTrue((boolean)body.contains("\"@type\":\"Organization\""));
        Assertions.assertTrue((boolean)body.contains("\"@type\":\"WebSite\""));
        Assertions.assertFalse((boolean)body.contains("</script>"));
    }

    @Test
    void omitsInvalidFaqAndEscapesBreakout() {
        Page page = this.context.create().page("/content/site/help", "help", "Help");
        this.context.create().resource(page.getPath() + "/jcr:content/root/jsonld", new Object[]{"sling:resourceType", "discoverability/components/jsonld", "schemaType", "FAQPage"});
        Optional json = this.service.buildJson(page, this.config);
        Assertions.assertTrue((boolean)json.isPresent());
        Assertions.assertFalse((boolean)((String)json.get()).contains("\"@type\":\"FAQPage\""));
        Assertions.assertTrue((boolean)JsonLdSafeJson.stringify((Object)"x</script>y").contains("\\u003c"));
    }

    @Test
    void disabledReturnsEmpty() {
        Page page = this.context.create().page("/content/site/x");
        ResolvedConfiguration off = ResolvedConfiguration.builder().projectRoot("/content/site").enabled(true).jsonLdEnabled(false).build();
        Assertions.assertFalse((boolean)this.service.buildJson(page, off).isPresent());
    }

    @Test
    void allowsOnlyOriginHostForAbsoluteImageUrls() {
        Page page = this.context.create().page("/content/site/img", "img", "Img");
        this.context.create().resource(page.getPath() + "/jcr:content/root/jsonld", new Object[]{"sling:resourceType", "discoverability/components/jsonld", "schemaType", "Article", "headline", "Img", "image", "https://evil.example/x.png"});
        String evil = (String)this.service.buildJson(page, this.config).get();
        Assertions.assertFalse((boolean)evil.contains("evil.example"));
        Assertions.assertFalse((boolean)evil.contains("\"image\""));

        Page ok = this.context.create().page("/content/site/img-ok", "img-ok", "ImgOk");
        this.context.create().resource(ok.getPath() + "/jcr:content/root/jsonld", new Object[]{"sling:resourceType", "discoverability/components/jsonld", "schemaType", "Article", "headline", "ImgOk", "image", "https://www.example.com/dam/x.png"});
        String body = (String)this.service.buildJson(ok, this.config).get();
        Assertions.assertTrue((boolean)body.contains("\"image\":\"https://www.example.com/dam/x.png\""));
    }

    @Test
    void dropsExternalOrganizationLogo() {
        Page page = this.context.create().page("/content/site/logo", "logo", "Logo");
        ResolvedConfiguration withLogo = ResolvedConfiguration.builder().projectRoot("/content/site").enabled(true).jsonLdEnabled(true).jsonLdOrganizationName("Example Company").jsonLdOrganizationLogoUrl("https://evil.example/logo.png").build();
        String body = (String)this.service.buildJson(page, withLogo).get();
        Assertions.assertTrue((boolean)body.contains("\"@type\":\"Organization\""));
        Assertions.assertFalse((boolean)body.contains("evil.example"));
    }

    @Test
    void stopsWalkingAtComponentCap() {
        Page page = this.context.create().page("/content/site/capped", "capped", "Capped");
        // Place components directly under jcr:content so visit counts are predictable
        // (page fixtures may add extra nodes under root/).
        // Distinct schema types so the registry's @id de-duplication does not mask the cap.
        String rt = "discoverability/components/jsonld";
        this.context.create().resource(page.getPath() + "/jcr:content/jsonld0", new Object[]{
                "sling:resourceType", rt, "schemaType", "Article", "headline", "Headline0"});
        this.context.create().resource(page.getPath() + "/jcr:content/jsonld1", new Object[]{
                "sling:resourceType", rt, "schemaType", "WebSite", "headline", "SiteName1"});
        this.context.create().resource(page.getPath() + "/jcr:content/jsonld2", new Object[]{
                "sling:resourceType", rt, "schemaType", "Organization", "headline", "OrgName2"});
        ResolvedConfiguration capped = ResolvedConfiguration.builder()
                .projectRoot("/content/site")
                .enabled(true)
                .jsonLdEnabled(true)
                .jsonLdAutoWebPage(false)
                .jsonLdAutoBreadcrumb(false)
                .jsonLdIncludeOrganization(false)
                .jsonLdIncludeWebSite(false)
                .jsonLdMaxComponents(2)
                .build();
        String body = this.service.buildJson(page, capped).get();
        // Cap counts JSON-LD components only: accept 0+1, skip 2.
        Assertions.assertTrue(body.contains("Headline0"));
        Assertions.assertTrue(body.contains("SiteName1"));
        Assertions.assertFalse(body.contains("OrgName2"));
    }

    @Test
    void stopsWalkingAtDepthCap() {
        Page page = this.context.create().page("/content/site/deep", "deep", "Deep");
        this.context.create().resource(page.getPath() + "/jcr:content/root/jsonld", new Object[]{"sling:resourceType", "discoverability/components/jsonld", "schemaType", "Article", "headline", "Shallow"});
        this.context.create().resource(page.getPath() + "/jcr:content/root/a/b/c/jsonld", new Object[]{"sling:resourceType", "discoverability/components/jsonld", "schemaType", "Article", "headline", "TooDeep"});
        ResolvedConfiguration shallow = ResolvedConfiguration.builder().projectRoot("/content/site").enabled(true).jsonLdEnabled(true).jsonLdAutoWebPage(false).jsonLdAutoBreadcrumb(false).jsonLdIncludeOrganization(false).jsonLdIncludeWebSite(false).jsonLdMaxDepth(3).build();
        String body = (String)this.service.buildJson(page, shallow).get();
        Assertions.assertTrue((boolean)body.contains("Shallow"));
        Assertions.assertFalse((boolean)body.contains("TooDeep"));
    }

    private static void set(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}

