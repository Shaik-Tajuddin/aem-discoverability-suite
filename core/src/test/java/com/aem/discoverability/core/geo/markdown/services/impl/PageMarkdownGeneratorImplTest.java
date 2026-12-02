package com.aem.discoverability.core.geo.markdown.services.impl;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import org.apache.sling.api.resource.ModifiableValueMap;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import com.aem.discoverability.core.geo.markdown.extractors.AccordionExtractor;
import com.aem.discoverability.core.geo.markdown.extractors.CarouselExtractor;
import com.aem.discoverability.core.geo.markdown.extractors.ComponentExtractorRegistry;
import com.aem.discoverability.core.geo.markdown.extractors.ContentFragmentExtractor;
import com.aem.discoverability.core.geo.markdown.extractors.ExperienceFragmentExtractor;
import com.aem.discoverability.core.geo.markdown.extractors.ImageExtractor;
import com.aem.discoverability.core.geo.markdown.extractors.TabsExtractor;
import com.aem.discoverability.core.geo.markdown.extractors.TeaserExtractor;
import com.aem.discoverability.core.geo.markdown.extractors.TextExtractor;
import com.aem.discoverability.core.geo.markdown.extractors.TitleExtractor;
import com.aem.discoverability.core.seo.robots.services.impl.DomainPolicyImpl;
import com.aem.discoverability.core.testcontext.TestDomainPolicy;
import com.aem.discoverability.core.seo.sitemap.api.DiscoverabilityPageProperties;
import com.aem.discoverability.core.seo.sitemap.api.ResolvedConfiguration;
import com.aem.discoverability.core.seo.sitemap.services.impl.CanonicalUrlServiceImpl;
import com.aem.discoverability.core.seo.sitemap.services.impl.PageEligibilityServiceImpl;
import com.aem.discoverability.core.testcontext.AppAemContext;
import com.day.cq.wcm.api.Page;

import io.wcm.testing.mock.aem.junit5.AemContext;
import io.wcm.testing.mock.aem.junit5.AemContextExtension;

@ExtendWith(AemContextExtension.class)
class PageMarkdownGeneratorImplTest {

    private final AemContext context = AppAemContext.newAemContext();
    private PageMarkdownGeneratorImpl generator;
    private ResolvedConfiguration config;

    @BeforeEach
    void setUp() throws Exception {
        DomainPolicyImpl domainPolicy = TestDomainPolicy.create();
        CanonicalUrlServiceImpl canonicalUrlService = new CanonicalUrlServiceImpl();
        set(canonicalUrlService, "domainPolicy", domainPolicy);
        PageEligibilityServiceImpl eligibility = new PageEligibilityServiceImpl();
        set(eligibility, "canonicalUrlService", canonicalUrlService);
        ComponentExtractorRegistry registry = new ComponentExtractorRegistry();
        registry.bindExtractor(new TitleExtractor());
        registry.bindExtractor(new TextExtractor());
        registry.bindExtractor(new ImageExtractor());
        registry.bindExtractor(new TeaserExtractor());
        registry.bindExtractor(new ContentFragmentExtractor());
        registry.bindExtractor(new TabsExtractor());
        registry.bindExtractor(new CarouselExtractor());
        registry.bindExtractor(new AccordionExtractor());
        generator = new PageMarkdownGeneratorImpl();
        set(generator, "pageEligibilityService", eligibility);
        set(generator, "canonicalUrlService", canonicalUrlService);
        set(generator, "extractorRegistry", registry);
        set(generator, "domainPolicy", domainPolicy);
        config = ResolvedConfiguration.builder()
                .projectRoot("/content/site")
                .enabled(true)
                .markdownEnabled(true)
                .markdownMaxReferences(25)
                .languageRoots(new String[] { "/content/site" })
                .locales(new String[] { "en" })
                .build();
    }

    @Test
    void generatesMarkdownFromTitleAndText() {
        Page page = enabledPage("/content/site/about", "About Us", "We help teams.");
        context.create().resource(page.getPath() + "/jcr:content/root/title",
                "sling:resourceType", "discoverability/components/title",
                "jcr:title", "Our Mission", "type", "h2");
        context.create().resource(page.getPath() + "/jcr:content/root/text",
                "sling:resourceType", "discoverability/components/text",
                "text", "<p>We build useful products.</p>");
        Optional<String> md = generator.generate(page, config);
        Assertions.assertTrue(md.isPresent());
        Assertions.assertTrue(md.get().startsWith("---\n"));
        Assertions.assertTrue(md.get().contains("title: About Us"));
        Assertions.assertTrue(md.get().contains("canonical_url: \"https://www.example.com/about\""));
        Assertions.assertTrue(md.get().contains("language:"));
        Assertions.assertTrue(md.get().contains("last_updated:"));
        Assertions.assertFalse(md.get().contains("| Metadata"));
        Assertions.assertTrue(md.get().contains("## Our Mission"));
        Assertions.assertTrue(md.get().contains("We build useful products."));
        Assertions.assertFalse(md.get().contains("sling:resourceType"));
    }

    @Test
    void emptyTitleFallsBackToPageTitle() {
        Page page = enabledPage("/content/site/about-empty-title", "About Us", null);
        context.create().resource(page.getPath() + "/jcr:content/root/title",
                "sling:resourceType", "wknd/components/title");
        Optional<String> md = generator.generate(page, config);
        Assertions.assertTrue(md.isPresent());
        Assertions.assertTrue(md.get().contains("title: About Us"));
        Assertions.assertTrue(md.get().contains("# About Us\n"));
    }

    @Test
    void teaserUsesJcrDescriptionAndTitleFromLinkedPage() {
        context.create().page("/content/site/linked", "linked", "San Diego Surf Spots");
        Page page = enabledPage("/content/site/home-teaser", "Home", null);
        context.create().resource(page.getPath() + "/jcr:content/root/teaser",
                "sling:resourceType", "wknd/components/teaser",
                "titleFromPage", true,
                "jcr:description", "<p>A skiers paradise far from crowds.</p>",
                "fileReference", "/content/dam/site/ski.jpg");
        context.create().resource(page.getPath() + "/jcr:content/root/teaser/actions/item0",
                "link", "/content/site/linked",
                "text", "View");
        Optional<String> md = generator.generate(page, config);
        Assertions.assertTrue(md.isPresent());
        Assertions.assertTrue(md.get().contains("### San Diego Surf Spots"));
        Assertions.assertTrue(md.get().contains("A skiers paradise far from crowds."));
    }

    @Test
    void tabsAndCarouselEmitAsciiStructure() {
        Page page = enabledPage("/content/site/structured", "Structured", null);
        context.create().resource(page.getPath() + "/jcr:content/root/carousel",
                "sling:resourceType", "wknd/components/carousel");
        context.create().resource(page.getPath() + "/jcr:content/root/carousel/slide1",
                "sling:resourceType", "wknd/components/teaser",
                "cq:panelTitle", "WKND Adventures",
                "jcr:title", "WKND Adventures");
        context.create().resource(page.getPath() + "/jcr:content/root/carousel/slide2",
                "sling:resourceType", "wknd/components/teaser",
                "cq:panelTitle", "San Diego Surf Spots");
        context.create().resource(page.getPath() + "/jcr:content/root/carousel/slide3",
                "sling:resourceType", "wknd/components/image",
                "cq:panelTitle", "Hero slide",
                "fileReference", "/content/dam/site/carousel-slide.jpg");
        context.create().resource(page.getPath() + "/jcr:content/root/tabs",
                "sling:resourceType", "wknd/components/tabs");
        context.create().resource(page.getPath() + "/jcr:content/root/tabs/overview",
                "sling:resourceType", "wknd/components/container",
                "cq:panelTitle", "Overview");
        context.create().resource(page.getPath() + "/jcr:content/root/tabs/overview/text",
                "sling:resourceType", "wknd/components/text",
                "text", "<p>Tab body overview.</p>");
        context.create().resource(page.getPath() + "/jcr:content/root/tabs/overview/nestedCarousel",
                "sling:resourceType", "wknd/components/carousel");
        context.create().resource(page.getPath() + "/jcr:content/root/tabs/overview/nestedCarousel/s1",
                "sling:resourceType", "wknd/components/teaser",
                "cq:panelTitle", "Nested Slide",
                "jcr:title", "Nested Slide");
        context.create().resource(page.getPath() + "/jcr:content/root/tabs/itinerary",
                "sling:resourceType", "wknd/components/text",
                "cq:panelTitle", "Itinerary",
                "text", "<p>Day one details.</p>");
        Optional<String> md = generator.generate(page, config);
        Assertions.assertTrue(md.isPresent());
        String body = md.get();
        Assertions.assertTrue(body.contains("Carousel"));
        Assertions.assertTrue(body.contains("| WKND Adventures"));
        Assertions.assertTrue(body.contains("| San Diego Surf Spots"));
        Assertions.assertTrue(body.contains("Hero slide"), "titled carousel image keeps panel title");
        Assertions.assertTrue(body.contains("![][image"), "carousel image slide should use image ref");
        Assertions.assertTrue(body.contains("[image0]: https://www.example.com/content/dam/site/carousel-slide.jpg"));
        Assertions.assertEquals(1, body.split("!\\[\\]\\[image0\\]", -1).length - 1,
                "carousel image must not be duplicated by walk");
        Assertions.assertTrue(body.contains("Tabs (2)") || body.contains("Tabs ("));
        Assertions.assertTrue(body.contains("Tab 1: Overview"));
        Assertions.assertTrue(body.contains("visible by default"));
        Assertions.assertTrue(body.contains("Tab 2: Itinerary"));
        Assertions.assertTrue(body.contains("hidden until clicked"));
        Assertions.assertTrue(body.contains("Nested Slide") || body.contains("Carousel"));
        Assertions.assertTrue(body.contains("Tab body overview."));
        Assertions.assertTrue(body.contains("Day one details."));
        Assertions.assertFalse(body.contains("### Overview"), "tab bodies live in the ASCII diagram only");
    }

    @Test
    void contentFragmentHonorsElementNamesAndItinerary() {
        context.create().resource("/content/dam/site/cf/jcr:content/data/master",
                "title", "Bali Surf Camp",
                "description", "<p>Warm water and tropical vibes.</p>",
                "itinerary", "<p><b>Keramas</b> famous break</p>",
                "gearList", "<ul><li>Surf shorts</li></ul>",
                "activity", "Surfing");
        Page page = enabledPage("/content/site/cf-page", "CF Page", null);
        context.create().resource(page.getPath() + "/jcr:content/root/cf_all",
                "sling:resourceType", "wknd/components/contentfragment",
                "fragmentPath", "/content/dam/site/cf");
        context.create().resource(page.getPath() + "/jcr:content/root/cf_itin",
                "sling:resourceType", "wknd/components/contentfragment",
                "fragmentPath", "/content/dam/site/cf",
                "elementNames", "itinerary");
        Optional<String> md = generator.generate(page, config);
        Assertions.assertTrue(md.isPresent());
        String body = md.get();
        Assertions.assertTrue(body.contains("### Bali Surf Camp"));
        Assertions.assertTrue(body.contains("Warm water and tropical vibes."));
        Assertions.assertTrue(body.contains("Keramas"));
        Assertions.assertTrue(body.contains("Surf shorts"));
        Assertions.assertTrue(body.contains("Surfing"));
    }

    @Test
    void pageDisabledReturnsEmpty() {
        Page page = context.create().page("/content/site/off", "off", "Off");
        Assertions.assertFalse(generator.generate(page, config).isPresent());
    }

    @Test
    void disabledReturnsEmpty() {
        Page page = enabledPage("/content/site/x", "X", null);
        ResolvedConfiguration off = ResolvedConfiguration.builder()
                .projectRoot("/content/site")
                .enabled(true)
                .markdownEnabled(false)
                .build();
        Assertions.assertFalse(generator.generate(page, off).isPresent());
    }

    @Test
    void metadataOffKeepsFrontMatterWithoutAsciiTable() {
        Page page = enabledPage("/content/site/nometa", "No Meta", "desc");
        ModifiableValueMap props = page.getContentResource().adaptTo(ModifiableValueMap.class);
        props.put(DiscoverabilityPageProperties.MARKDOWN_INCLUDE_METADATA, false);
        context.create().resource(page.getPath() + "/jcr:content/root/text",
                "sling:resourceType", "discoverability/components/text",
                "text", "<p>Body only.</p>");
        Optional<String> md = generator.generate(page, config);
        Assertions.assertTrue(md.isPresent());
        Assertions.assertTrue(md.get().startsWith("---\n"));
        Assertions.assertTrue(md.get().contains("canonical_url:"));
        Assertions.assertFalse(md.get().contains("| Metadata"));
        Assertions.assertTrue(md.get().contains("Body only."));
    }

    @Test
    void imagesUseReferenceStyleWithDefsAtEnd() {
        Page page = enabledPage("/content/site/gallery", "Gallery", null);
        context.create().resource(page.getPath() + "/jcr:content/root/img1",
                "sling:resourceType", "discoverability/components/image",
                "fileReference", "/content/dam/site/a.jpg");
        context.create().resource(page.getPath() + "/jcr:content/root/img2",
                "sling:resourceType", "discoverability/components/image",
                "fileReference", "/content/dam/site/b.jpg");
        context.create().resource(page.getPath() + "/jcr:content/root/img1dup",
                "sling:resourceType", "discoverability/components/image",
                "fileReference", "/content/dam/site/a.jpg");
        context.create().resource(page.getPath() + "/jcr:content/root/teaser",
                "sling:resourceType", "discoverability/components/teaser",
                "jcr:title", "Card",
                "fileReference", "/content/dam/site/c.jpg",
                "linkURL", "/content/site/about");
        Optional<String> md = generator.generate(page, config);
        Assertions.assertTrue(md.isPresent());
        String body = md.get();
        Assertions.assertTrue(body.contains("![][image0]"));
        Assertions.assertTrue(body.contains("![][image1]"));
        Assertions.assertTrue(body.contains("![][image2]"));
        Assertions.assertFalse(body.contains("![](https://"));
        int defs = body.indexOf("[image0]: https://www.example.com/content/dam/site/a.jpg");
        int inline = body.indexOf("![][image0]");
        Assertions.assertTrue(defs > inline);
        Assertions.assertTrue(body.contains("[image1]: https://www.example.com/content/dam/site/b.jpg"));
        Assertions.assertTrue(body.contains("[image2]: https://www.example.com/content/dam/site/c.jpg"));
        // duplicate URL reuses image0
        Assertions.assertEquals(2, body.split("!\\[\\]\\[image0\\]", -1).length - 1);
    }

    @Test
    void metadataOnAddsAsciiTitleDescriptionTable() {
        Page page = enabledPage("/content/site/withmeta", "About", "We help teams scale.");
        ModifiableValueMap props = page.getContentResource().adaptTo(ModifiableValueMap.class);
        props.put(DiscoverabilityPageProperties.MARKDOWN_INCLUDE_METADATA, true);
        Optional<String> md = generator.generate(page, config);
        Assertions.assertTrue(md.isPresent());
        Assertions.assertTrue(md.get().startsWith("---\n"));
        Assertions.assertTrue(md.get().contains("| Metadata"));
        Assertions.assertTrue(md.get().contains("| Title"));
        Assertions.assertTrue(md.get().contains("About"));
        Assertions.assertTrue(md.get().contains("| Description"));
        Assertions.assertTrue(md.get().contains("We help teams scale."));
    }

    @Test
    void excludesComponentSubtreeByNodeName() {
        Page page = enabledPage("/content/site/ex1", "Ex1", null);
        context.create().resource(page.getPath() + "/jcr:content/root/keep",
                "sling:resourceType", "discoverability/components/text",
                "text", "<p>Keep me</p>");
        context.create().resource(page.getPath() + "/jcr:content/root/secret",
                "sling:resourceType", "discoverability/components/text",
                "text", "<p>Hide me</p>");
        ModifiableValueMap props = page.getContentResource().adaptTo(ModifiableValueMap.class);
        props.put(DiscoverabilityPageProperties.MARKDOWN_EXCLUDE_COMPONENTS, new String[] { "secret" });
        Optional<String> md = generator.generate(page, config);
        Assertions.assertTrue(md.isPresent());
        Assertions.assertTrue(md.get().contains("Keep me"));
        Assertions.assertFalse(md.get().contains("Hide me"));
    }

    @Test
    void excludesComponentByResourceTypeAlias() {
        Page page = enabledPage("/content/site/ex2", "Ex2", null);
        context.create().resource(page.getPath() + "/jcr:content/root/title",
                "sling:resourceType", "discoverability/components/title",
                "jcr:title", "Visible", "type", "h2");
        context.create().resource(page.getPath() + "/jcr:content/root/promo",
                "sling:resourceType", "discoverability/components/text",
                "text", "<p>Promo</p>");
        ModifiableValueMap props = page.getContentResource().adaptTo(ModifiableValueMap.class);
        props.put(DiscoverabilityPageProperties.MARKDOWN_EXCLUDE_COMPONENTS,
                new String[] { "components/text" });
        Optional<String> md = generator.generate(page, config);
        Assertions.assertTrue(md.isPresent());
        Assertions.assertTrue(md.get().contains("## Visible"));
        Assertions.assertFalse(md.get().contains("Promo"));
    }

    @Test
    void damOverrideServesAsset() throws Exception {
        Page page = enabledPage("/content/site/dam", "Dam", null);
        byte[] bytes = "# From DAM\n\nOverride body.\n".getBytes(StandardCharsets.UTF_8);
        context.create().resource("/content/dam/site/override.md/jcr:content",
                "jcr:mimeType", "text/markdown",
                "jcr:data", bytes);
        ModifiableValueMap props = page.getContentResource().adaptTo(ModifiableValueMap.class);
        props.put(DiscoverabilityPageProperties.MARKDOWN_DAM_OVERRIDE, "/content/dam/site/override.md");
        Optional<String> md = generator.generate(page, config);
        Assertions.assertTrue(md.isPresent());
        Assertions.assertTrue(md.get().contains("From DAM"));
        Assertions.assertTrue(md.get().contains("Override body."));
    }

    @Test
    void damOverrideMissingFailsClosed() {
        Page page = enabledPage("/content/site/dam-missing", "Dam", null);
        ModifiableValueMap props = page.getContentResource().adaptTo(ModifiableValueMap.class);
        props.put(DiscoverabilityPageProperties.MARKDOWN_DAM_OVERRIDE, "/content/dam/site/missing.md");
        Assertions.assertFalse(generator.generate(page, config).isPresent());
    }

    @Test
    void damOverrideTraversalRejected() {
        Page page = enabledPage("/content/site/dam-trav", "Dam", null);
        context.create().resource("/content/site/secret.md/jcr:content",
                "jcr:mimeType", "text/markdown",
                "jcr:data", "# leaked\n".getBytes(StandardCharsets.UTF_8));
        ModifiableValueMap props = page.getContentResource().adaptTo(ModifiableValueMap.class);
        props.put(DiscoverabilityPageProperties.MARKDOWN_DAM_OVERRIDE, "/content/dam/../site/secret.md");
        Assertions.assertFalse(generator.generate(page, config).isPresent());
    }

    @Test
    void frontMatterEscapesNewlinesInTitle() {
        Page page = enabledPage("/content/site/nl-title", "Line1\nLine2", null);
        Optional<String> md = generator.generate(page, config);
        Assertions.assertTrue(md.isPresent());
        Assertions.assertTrue(md.get().contains("title: \"Line1\\nLine2\""));
        Assertions.assertFalse(md.get().contains("title: \"Line1\nLine2\""));
    }

    @Test
    void accordionPanelTextAppearsOnce() {
        Page page = enabledPage("/content/site/faq", "FAQ", null);
        String accordion = page.getPath() + "/jcr:content/root/accordion";
        context.create().resource(accordion,
                "sling:resourceType", "discoverability/components/accordion");
        context.create().resource(accordion + "/item1",
                "cq:panelTitle", "Q1");
        context.create().resource(accordion + "/item1/text",
                "sling:resourceType", "discoverability/components/text",
                "text", "<p>Unique accordion answer</p>");
        Optional<String> md = generator.generate(page, config);
        Assertions.assertTrue(md.isPresent());
        Assertions.assertTrue(md.get().contains("### Q1"));
        Assertions.assertEquals(1, md.get().split("Unique accordion answer", -1).length - 1);
    }

    @Test
    void accordionNestedAndExcludeHonored() {
        Page page = enabledPage("/content/site/faq-nested", "FAQ Nested", null);
        String accordion = page.getPath() + "/jcr:content/root/accordion";
        context.create().resource(accordion,
                "sling:resourceType", "discoverability/components/accordion");
        context.create().resource(accordion + "/item1", "cq:panelTitle", "Keep");
        context.create().resource(accordion + "/item1/text",
                "sling:resourceType", "discoverability/components/text",
                "text", "<p>First para</p><p>Second para</p>");
        context.create().resource(accordion + "/item1/teaser",
                "sling:resourceType", "discoverability/components/teaser",
                "jcr:title", "Nested teaser");
        context.create().resource(accordion + "/item1/secret",
                "sling:resourceType", "discoverability/components/text",
                "text", "<p>Hidden under accordion</p>");
        ModifiableValueMap props = page.getContentResource().adaptTo(ModifiableValueMap.class);
        props.put(DiscoverabilityPageProperties.MARKDOWN_EXCLUDE_COMPONENTS, new String[] { "secret" });
        Optional<String> md = generator.generate(page, config);
        Assertions.assertTrue(md.isPresent());
        String body = md.get();
        Assertions.assertTrue(body.contains("### Keep"));
        Assertions.assertTrue(body.contains("First para"));
        Assertions.assertTrue(body.contains("Second para"));
        Assertions.assertTrue(body.indexOf("First para") < body.indexOf("Second para"));
        Assertions.assertTrue(body.contains("Nested teaser"));
        Assertions.assertFalse(body.contains("Hidden under accordion"));
    }

    @Test
    void excludesComponentInsideTabs() {
        Page page = enabledPage("/content/site/tabs-ex", "Tabs Ex", null);
        context.create().resource(page.getPath() + "/jcr:content/root/tabs",
                "sling:resourceType", "wknd/components/tabs");
        context.create().resource(page.getPath() + "/jcr:content/root/tabs/overview",
                "cq:panelTitle", "Overview");
        context.create().resource(page.getPath() + "/jcr:content/root/tabs/overview/keep",
                "sling:resourceType", "discoverability/components/text",
                "text", "<p>Visible in tab</p>");
        context.create().resource(page.getPath() + "/jcr:content/root/tabs/overview/secret",
                "sling:resourceType", "discoverability/components/text",
                "text", "<p>Secret in tab</p>");
        ModifiableValueMap props = page.getContentResource().adaptTo(ModifiableValueMap.class);
        props.put(DiscoverabilityPageProperties.MARKDOWN_EXCLUDE_COMPONENTS, new String[] { "secret" });
        Optional<String> md = generator.generate(page, config);
        Assertions.assertTrue(md.isPresent());
        Assertions.assertTrue(md.get().contains("Visible in tab"));
        Assertions.assertFalse(md.get().contains("Secret in tab"));
    }

    @Test
    void structureImagesHonorMaxReferences() {
        ResolvedConfiguration tight = ResolvedConfiguration.builder()
                .projectRoot("/content/site")
                .enabled(true)
                .markdownEnabled(true)
                .markdownMaxReferences(1)
                .languageRoots(new String[] { "/content/site" })
                .locales(new String[] { "en" })
                .build();
        Page page = enabledPage("/content/site/refs", "Refs", null);
        context.create().resource(page.getPath() + "/jcr:content/root/carousel",
                "sling:resourceType", "wknd/components/carousel");
        context.create().resource(page.getPath() + "/jcr:content/root/carousel/slide1",
                "sling:resourceType", "wknd/components/image",
                "fileReference", "/content/dam/site/a.jpg");
        context.create().resource(page.getPath() + "/jcr:content/root/carousel/slide2",
                "sling:resourceType", "wknd/components/image",
                "fileReference", "/content/dam/site/b.jpg");
        Optional<String> md = generator.generate(page, tight);
        Assertions.assertTrue(md.isPresent());
        Assertions.assertTrue(md.get().contains("[image0]:"));
        Assertions.assertFalse(md.get().contains("[image1]:"));
    }

    @Test
    void contentFragmentUnsafePathRejected() {
        Page page = enabledPage("/content/site/cf-bad", "CF", null);
        context.create().resource(page.getPath() + "/jcr:content/root/cf",
                "sling:resourceType", "discoverability/components/contentfragment",
                "fragmentPath", "/content/site/../etc/secret");
        Optional<String> md = generator.generate(page, config);
        Assertions.assertTrue(md.isPresent());
        Assertions.assertFalse(md.get().toLowerCase().contains("secret"));
    }

    @Test
    void experienceFragmentUnsafePathRejected() throws Exception {
        ComponentExtractorRegistry registry = new ComponentExtractorRegistry();
        registry.bindExtractor(new TextExtractor());
        ExperienceFragmentExtractor xf = new ExperienceFragmentExtractor();
        set(xf, "registry", registry);
        registry.bindExtractor(xf);
        set(generator, "extractorRegistry", registry);

        context.create().resource("/etc/secret/jcr:content/root/text",
                "sling:resourceType", "discoverability/components/text",
                "text", "<p>leaked xf body</p>");
        Page page = enabledPage("/content/site/xf-bad", "XF", null);
        context.create().resource(page.getPath() + "/jcr:content/root/xf",
                "sling:resourceType", "discoverability/components/experiencefragment",
                "fragmentVariationPath", "/content/site/../etc/secret");
        Optional<String> md = generator.generate(page, config);
        Assertions.assertTrue(md.isPresent());
        Assertions.assertFalse(md.get().contains("leaked xf body"));
    }

    @Test
    void unsafeImageDoesNotBurnReferenceBudget() {
        ResolvedConfiguration tight = ResolvedConfiguration.builder()
                .projectRoot("/content/site")
                .enabled(true)
                .markdownEnabled(true)
                .markdownMaxReferences(1)
                .languageRoots(new String[] { "/content/site" })
                .locales(new String[] { "en" })
                .build();
        Page page = enabledPage("/content/site/img-budget", "Img", null);
        context.create().resource(page.getPath() + "/jcr:content/root/bad",
                "sling:resourceType", "wknd/components/image",
                "fileReference", "/etc/secret.jpg");
        context.create().resource(page.getPath() + "/jcr:content/root/good",
                "sling:resourceType", "wknd/components/image",
                "fileReference", "/content/dam/site/ok.jpg");
        Optional<String> md = generator.generate(page, tight);
        Assertions.assertTrue(md.isPresent());
        Assertions.assertTrue(md.get().contains("[image0]: https://www.example.com/content/dam/site/ok.jpg"));
    }

    @Test
    void textExtractorKeepsParagraphBreaks() {
        Page page = enabledPage("/content/site/paras", "Paras", null);
        context.create().resource(page.getPath() + "/jcr:content/root/text",
                "sling:resourceType", "discoverability/components/text",
                "text", "<p>First para</p><p>Second para</p>");
        Optional<String> md = generator.generate(page, config);
        Assertions.assertTrue(md.isPresent());
        Assertions.assertTrue(md.get().contains("First para"));
        Assertions.assertTrue(md.get().contains("Second para"));
        int first = md.get().indexOf("First para");
        int second = md.get().indexOf("Second para");
        Assertions.assertTrue(first < second);
        Assertions.assertTrue(md.get().substring(first, second).contains("\n"));
    }

    @Test
    void ambiguousExtractorsAreSkipped() throws Exception {
        ComponentExtractorRegistry registry = new ComponentExtractorRegistry();
        registry.bindExtractor(new TitleExtractor());
        registry.bindExtractor(new TitleExtractor());
        set(generator, "extractorRegistry", registry);
        Page page = enabledPage("/content/site/amb", "Amb", null);
        context.create().resource(page.getPath() + "/jcr:content/root/title",
                "sling:resourceType", "discoverability/components/title",
                "jcr:title", "Should Skip");
        Optional<String> md = generator.generate(page, config);
        Assertions.assertTrue(md.isPresent());
        Assertions.assertFalse(md.get().contains("Should Skip"));
        Assertions.assertTrue(md.get().contains("title: Amb"));
    }

    private Page enabledPage(String path, String title, String description) {
        Page page = context.create().page(path, path.substring(path.lastIndexOf('/') + 1), title);
        ModifiableValueMap props = page.getContentResource().adaptTo(ModifiableValueMap.class);
        props.put(DiscoverabilityPageProperties.MARKDOWN_ENABLED, true);
        if (description != null) {
            props.put("jcr:description", description);
        }
        return page;
    }

    private static void set(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
