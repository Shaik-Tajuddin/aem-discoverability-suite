package com.aem.discoverability.core.seo.sitemap.services.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.apache.sling.testing.mock.caconfig.MockContextAwareConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import com.aem.discoverability.core.aeo.jsonld.configs.JsonLdConfig;
import com.aem.discoverability.core.geo.llm.configs.LlmsConfig;
import com.aem.discoverability.core.geo.markdown.configs.MarkdownConfig;
import com.aem.discoverability.core.seo.robots.configs.RobotsConfig;
import com.aem.discoverability.core.seo.sitemap.api.ResolvedConfiguration;
import com.aem.discoverability.core.seo.sitemap.configs.SitemapConfig;
import com.aem.discoverability.core.testcontext.AppAemContext;
import com.aem.discoverability.core.testcontext.TestDomainPolicy;

import io.wcm.testing.mock.aem.junit5.AemContext;
import io.wcm.testing.mock.aem.junit5.AemContextExtension;

@ExtendWith(AemContextExtension.class)
class ResolvedConfigurationServiceImplTest {

    private final AemContext context = AppAemContext.newAemContext();
    private ResolvedConfigurationServiceImpl service;

    @BeforeEach
    void setUp() throws Exception {
        MockContextAwareConfig.registerAnnotationClasses(context,
                RobotsConfig.class, SitemapConfig.class, MarkdownConfig.class, LlmsConfig.class,
                JsonLdConfig.class);

        service = new ResolvedConfigurationServiceImpl();
        set(service, "projectResolver", new ProjectResolverImpl());
        set(service, "domainPolicy", TestDomainPolicy.create());
    }

    @Test
    void buildsImmutableSnapshotWithFeaturesOffByDefault() {
        context.create().resource("/conf/site");
        context.create().resource("/content/site", "sling:configRef", "/conf/site");
        context.create().resource("/content/site/page");

        Optional<ResolvedConfiguration> resolved =
                service.resolve(context.resourceResolver().getResource("/content/site/page"));

        assertTrue(resolved.isPresent());
        ResolvedConfiguration snapshot = resolved.get();
        assertEquals("/content/site", snapshot.getProjectRoot());
        assertFalse(snapshot.isEnabled());
        assertFalse(snapshot.isRobotsEnabled());
        assertFalse(snapshot.isSitemapEnabled());
        assertFalse(snapshot.isMarkdownEnabled());
        assertFalse(snapshot.isLlmsEnabled());
        assertFalse(snapshot.isJsonLdEnabled());
    }

    @Test
    void failsClosedWhenFeatureEnabledWithoutExternalizer() throws Exception {
        set(service, "domainPolicy", TestDomainPolicy.create(null));
        context.create().resource("/conf/site");
        context.create().resource("/content/site", "sling:configRef", "/conf/site");
        context.create().resource("/content/site/page");
        MockContextAwareConfig.writeConfiguration(context, "/content/site", MarkdownConfig.class,
                "enabled", true);

        assertFalse(service.resolve(context.resourceResolver().getResource("/content/site/page"))
                .isPresent());
    }

    @Test
    void resolvesWhenMarkdownEnabledWithExternalizer() {
        context.create().resource("/conf/site");
        context.create().resource("/content/site", "sling:configRef", "/conf/site");
        context.create().resource("/content/site/page");
        MockContextAwareConfig.writeConfiguration(context, "/content/site", MarkdownConfig.class,
                "enabled", true);

        Optional<ResolvedConfiguration> resolved =
                service.resolve(context.resourceResolver().getResource("/content/site/page"));

        assertTrue(resolved.isPresent());
        assertTrue(resolved.get().isMarkdownEnabled());
    }

    @Test
    void jsonLdEnabledFromConfigAndCountsAsFeature() {
        context.create().resource("/conf/site");
        context.create().resource("/content/site", "sling:configRef", "/conf/site");
        context.create().resource("/content/site/page");
        MockContextAwareConfig.writeConfiguration(context, "/content/site", JsonLdConfig.class,
                "enabled", true,
                "organizationName", "Acme Org",
                "organizationLogoUrl", "https://www.example.com/logo.png",
                "websiteName", "Acme Site",
                "includeOrganization", true,
                "includeWebSite", false,
                "autoWebPage", false,
                "autoBreadcrumb", true,
                "maxDepth", 7,
                "maxComponents", 33);

        ResolvedConfiguration snapshot =
                service.resolve(context.resourceResolver().getResource("/content/site/page")).orElseThrow();

        assertTrue(snapshot.isJsonLdEnabled());
        assertTrue(snapshot.isEnabled());
        assertEquals("Acme Org", snapshot.getJsonLdOrganizationName());
        assertEquals("https://www.example.com/logo.png", snapshot.getJsonLdOrganizationLogoUrl());
        assertEquals("Acme Site", snapshot.getJsonLdWebsiteName());
        assertTrue(snapshot.isJsonLdIncludeOrganization());
        assertFalse(snapshot.isJsonLdIncludeWebSite());
        assertFalse(snapshot.isJsonLdAutoWebPage());
        assertTrue(snapshot.isJsonLdAutoBreadcrumb());
        assertEquals(7, snapshot.getJsonLdMaxDepth());
        assertEquals(33, snapshot.getJsonLdMaxComponents());
    }

    @Test
    void clampsMaxDepthToCeiling() {
        context.create().resource("/conf/site");
        context.create().resource("/content/site", "sling:configRef", "/conf/site");
        context.create().resource("/content/site/page");
        MockContextAwareConfig.writeConfiguration(context, "/content/site", SitemapConfig.class,
                "enabled", true, "maxDepth", 5000);

        ResolvedConfiguration snapshot =
                service.resolve(context.resourceResolver().getResource("/content/site/page")).orElseThrow();

        assertEquals(50, snapshot.getMaxDepth());
    }

    private static void set(Object target, String fieldName, Object value) throws Exception {
        var field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
