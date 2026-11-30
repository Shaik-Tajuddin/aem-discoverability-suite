package com.aem.discoverability.core.seo.sitemap.services.impl;

import java.util.Optional;

import org.apache.sling.api.resource.Resource;
import org.apache.sling.caconfig.ConfigurationBuilder;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

import com.aem.discoverability.core.aeo.jsonld.configs.JsonLdConfig;
import com.aem.discoverability.core.geo.llm.configs.LlmsConfig;
import com.aem.discoverability.core.geo.markdown.configs.MarkdownConfig;
import com.aem.discoverability.core.seo.robots.api.DomainPolicy;
import com.aem.discoverability.core.seo.robots.configs.RobotsConfig;
import com.aem.discoverability.core.seo.sitemap.api.ProjectResolution;
import com.aem.discoverability.core.seo.sitemap.api.ProjectResolver;
import com.aem.discoverability.core.seo.sitemap.api.ResolvedConfiguration;
import com.aem.discoverability.core.seo.sitemap.api.ResolvedConfigurationService;
import com.aem.discoverability.core.seo.sitemap.configs.SitemapConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Assembles an immutable configuration snapshot after fail-closed project resolution.
 */
@Component(service = ResolvedConfigurationService.class)
public class ResolvedConfigurationServiceImpl implements ResolvedConfigurationService {
    private static final Logger LOG = LoggerFactory.getLogger(ResolvedConfigurationServiceImpl.class);

    /** Hard ceiling on traversal depth regardless of configuration. */
    static final int MAX_DEPTH_CEILING = 50;

    @Reference
    private ProjectResolver projectResolver;

    @Reference
    private DomainPolicy domainPolicy;

    @Override
    public Optional<ResolvedConfiguration> resolve(Resource resource) {
        LOG.debug("ResolvedConfigurationServiceImpl enter");
        ProjectResolution resolution = projectResolver.resolve(resource);
        if (!resolution.isResolved()) {
            LOG.error("Resolved configuration failure");
            return Optional.empty();
        }

        ConfigurationBuilder builder = resource.adaptTo(ConfigurationBuilder.class);
        if (builder == null) {
            return Optional.empty();
        }

        RobotsConfig robots = builder.as(RobotsConfig.class);
        SitemapConfig sitemap = builder.as(SitemapConfig.class);
        MarkdownConfig markdown = builder.as(MarkdownConfig.class);
        LlmsConfig llms = builder.as(LlmsConfig.class);

        JsonLdConfig jsonLd = builder.as(JsonLdConfig.class);

        boolean anyFeature = robots.enabled() || sitemap.enabled() || markdown.enabled() || llms.enabled()
                || jsonLd.enabled();

        int batchSize = sitemap.enabled() ? sitemap.batchSize()
                : llms.enabled() ? llms.batchSize() : 100;
        int configuredDepth = sitemap.enabled() ? sitemap.maxDepth()
                : llms.enabled() ? llms.maxDepth() : 20;
        int maxDepth = Math.min(MAX_DEPTH_CEILING, configuredDepth);

        ResolvedConfiguration snapshot = ResolvedConfiguration.builder()
                .projectRoot(resolution.getProjectRoot().orElse(""))
                .enabled(anyFeature)
                .robotsEnabled(robots.enabled())
                .sitemapEnabled(sitemap.enabled())
                .markdownEnabled(markdown.enabled())
                .llmsEnabled(llms.enabled())
                .jsonLdEnabled(jsonLd.enabled())
                .jsonLdOrganizationName(jsonLd.organizationName())
                .jsonLdOrganizationLogoUrl(jsonLd.organizationLogoUrl())
                .jsonLdWebsiteName(jsonLd.websiteName())
                .jsonLdIncludeOrganization(jsonLd.includeOrganization())
                .jsonLdIncludeWebSite(jsonLd.includeWebSite())
                .jsonLdAutoWebPage(jsonLd.autoWebPage())
                .jsonLdAutoBreadcrumb(jsonLd.autoBreadcrumb())
                .jsonLdMaxDepth(jsonLd.maxDepth())
                .jsonLdMaxComponents(jsonLd.maxComponents())
                .languageRoots(sitemap.languageRoots())
                .locales(sitemap.locales())
                .sameRelativePathEnabled(sitemap.sameRelativePathEnabled())
                .explicitMappings(sitemap.explicitMappings())
                .xDefaultPath(sitemap.xDefaultPath())
                .batchSize(batchSize)
                .maxDepth(maxDepth)
                .timeoutMs(markdown.timeoutMs())
                .maxOutputBytes(markdown.maxOutputBytes())
                .robotsUserAgents(robots.userAgents())
                .robotsAllowRules(robots.allowRules())
                .robotsDisallowRules(robots.disallowRules())
                .robotsManualSitemapUrls(robots.manualSitemapUrls())
                .robotsCacheMaxAgeSeconds(robots.cacheMaxAgeSeconds())
                .sitemapMaxUrlsPerFile(sitemap.maxUrlsPerFile())
                .sitemapMaxBytesPerFile(sitemap.maxBytesPerFile())
                .sitemapIncludeLastModified(sitemap.includeLastModified())
                .sitemapIncludeHreflang(sitemap.includeHreflang())
                .sitemapCacheMaxAgeSeconds(sitemap.cacheMaxAgeSeconds())
                .markdownMaxComponentDepth(markdown.maxComponentDepth())
                .markdownMaxComponents(markdown.maxComponents())
                .markdownMaxReferences(markdown.maxReferences())
                .markdownCacheMaxAgeSeconds(markdown.cacheMaxAgeSeconds())
                .llmsSiteName(llms.siteName())
                .llmsSummary(llms.summary())
                .llmsContextText(llms.contextText())
                .llmsSections(llms.sections())
                .llmsIncludePaths(llms.includePaths())
                .llmsExcludePaths(llms.excludePaths())
                .llmsMaxLinks(llms.maxLinks())
                .llmsMaxOutputBytes(llms.maxOutputBytes())
                .llmsCacheMaxAgeSeconds(llms.cacheMaxAgeSeconds())
                .build();

        if (snapshot.isEnabled() && domainPolicy.publicOrigin(resource.getResourceResolver(), snapshot).isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(snapshot);
    }
}
