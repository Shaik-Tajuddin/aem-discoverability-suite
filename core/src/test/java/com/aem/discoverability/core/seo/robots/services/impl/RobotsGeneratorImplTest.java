package com.aem.discoverability.core.seo.robots.services.impl;

import static org.mockito.Mockito.mock;

import java.lang.reflect.Field;

import org.apache.sling.api.resource.ResourceResolver;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.aem.discoverability.core.seo.sitemap.api.ResolvedConfiguration;
import com.aem.discoverability.core.testcontext.TestDomainPolicy;

class RobotsGeneratorImplTest {

    private final RobotsGeneratorImpl generator = new RobotsGeneratorImpl();
    private final ResourceResolver resolver = mock(ResourceResolver.class);

    @BeforeEach
    void setUp() throws Exception {
        DomainPolicyImpl domainPolicy = TestDomainPolicy.create();
        Field domainField = RobotsGeneratorImpl.class.getDeclaredField("domainPolicy");
        domainField.setAccessible(true);
        domainField.set(generator, domainPolicy);
    }

    @Test
    void disabledReturnsEmpty() {
        ResolvedConfiguration config = baseBuilder().robotsEnabled(false).build();
        Assertions.assertEquals("", generator.generate(resolver, config));
    }

    @Test
    void emitsRules() {
        ResolvedConfiguration config = baseBuilder()
                .enabled(true)
                .robotsEnabled(true)
                .robotsAllowRules(new String[] { "/" })
                .robotsDisallowRules(new String[] { "/internal/" })
                .build();
        String body = generator.generate(resolver, config);
        Assertions.assertTrue(body.contains("User-agent: *"));
        Assertions.assertTrue(body.contains("Allow: /"));
        Assertions.assertTrue(body.contains("Disallow: /internal/"));
    }

    @Test
    void sitemapUrlsValidateHost() {
        ResolvedConfiguration config = baseBuilder()
                .enabled(true)
                .robotsEnabled(true)
                .robotsManualSitemapUrls(new String[] {
                        "https://www.example.com/sitemap.xml",
                        "https://evil.example/sitemap.xml"
                })
                .build();
        String body = generator.generate(resolver, config);
        Assertions.assertTrue(body.contains("Sitemap: https://www.example.com/sitemap.xml"));
        Assertions.assertFalse(body.contains("evil.example"));
    }

    @Test
    void autoSitemapEmittedWhenSitemapEnabledAndNoManual() {
        ResolvedConfiguration config = baseBuilder()
                .enabled(true)
                .robotsEnabled(true)
                .sitemapEnabled(true)
                .build();
        String body = generator.generate(resolver, config);
        Assertions.assertTrue(body.contains("Sitemap: https://www.example.com/sitemap.xml"));
    }

    @Test
    void autoSitemapEmittedWhenAllManualRejected() {
        ResolvedConfiguration config = baseBuilder()
                .enabled(true)
                .robotsEnabled(true)
                .sitemapEnabled(true)
                .robotsManualSitemapUrls(new String[] { "https://evil.example/sitemap.xml" })
                .build();
        String body = generator.generate(resolver, config);
        Assertions.assertTrue(body.contains("Sitemap: https://www.example.com/sitemap.xml"));
        Assertions.assertFalse(body.contains("evil.example"));
    }

    @Test
    void autoSitemapSkippedWhenManualEmittedOrSitemapDisabled() {
        ResolvedConfiguration manual = baseBuilder()
                .enabled(true)
                .robotsEnabled(true)
                .sitemapEnabled(true)
                .robotsManualSitemapUrls(new String[] { "https://www.example.com/custom.xml" })
                .build();
        String manualBody = generator.generate(resolver, manual);
        Assertions.assertTrue(manualBody.contains("Sitemap: https://www.example.com/custom.xml"));
        Assertions.assertFalse(manualBody.contains("/sitemap.xml"));

        ResolvedConfiguration disabled = baseBuilder()
                .enabled(true)
                .robotsEnabled(true)
                .sitemapEnabled(false)
                .build();
        Assertions.assertFalse(generator.generate(resolver, disabled).contains("Sitemap:"));
    }

    @Test
    void rejectsInjectedRobotsLines() {
        ResolvedConfiguration config = baseBuilder()
                .enabled(true)
                .robotsEnabled(true)
                .robotsUserAgents(new String[] { "*", "Bot\r\nDisallow: /", "" })
                .robotsAllowRules(new String[] { "/\nUser-agent: evil", "/ok/", "http://x/y", "  " })
                .robotsDisallowRules(new String[] { "/private/\rUser-agent: evil2", "/secret/" })
                .build();
        String body = generator.generate(resolver, config);
        Assertions.assertFalse(body.contains("evil"));
        Assertions.assertFalse(body.contains("Bot"));
        Assertions.assertFalse(body.contains("http://x"));
        Assertions.assertEquals(1, body.split("User-agent:", -1).length - 1);
        Assertions.assertTrue(body.contains("Allow: /ok/"));
        Assertions.assertTrue(body.contains("Disallow: /secret/"));
    }

    @Test
    void allRejectedUserAgentsReturnsEmpty() {
        ResolvedConfiguration config = baseBuilder()
                .enabled(true)
                .robotsEnabled(true)
                .robotsUserAgents(new String[] { "Bot\nEvil", "", "\r\n" })
                .sitemapEnabled(true)
                .build();
        Assertions.assertEquals("", generator.generate(resolver, config));
    }

    private static ResolvedConfiguration.Builder baseBuilder() {
        return ResolvedConfiguration.builder()
                .projectRoot("/content/site");
    }
}
