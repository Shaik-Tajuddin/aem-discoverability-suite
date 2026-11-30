package com.aem.discoverability.core.geo.markdown.models;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.apache.commons.lang3.StringUtils;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ResourceResolver;
import org.apache.sling.api.resource.ResourceUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.aem.discoverability.core.geo.markdown.util.MarkdownExcludeSupport;
import com.aem.discoverability.core.seo.robots.api.DomainPolicy;
import com.aem.discoverability.core.seo.sitemap.api.ResolvedConfiguration;
import com.aem.discoverability.core.seo.sitemap.services.impl.ProjectResolverImpl;

public final class MarkdownContextImpl implements MarkdownContext {
    private static final Logger LOG = LoggerFactory.getLogger(MarkdownContextImpl.class);
    private final ResolvedConfiguration configuration;
    private final ResourceResolver resourceResolver;
    private final DomainPolicy domainPolicy;
    private final long deadlineMs;
    private final Set<String> excludes;
    private final LinkedHashMap<String, String> imageDefinitions = new LinkedHashMap<>();
    private final Map<String, String> imageUrlToId = new LinkedHashMap<>();
    private int components;
    private int references;

    public MarkdownContextImpl(ResolvedConfiguration configuration, ResourceResolver resourceResolver,
            DomainPolicy domainPolicy, long deadlineMs) {
        this(configuration, resourceResolver, domainPolicy, deadlineMs, Collections.emptySet());
    }

    public MarkdownContextImpl(ResolvedConfiguration configuration, ResourceResolver resourceResolver,
            DomainPolicy domainPolicy, long deadlineMs, Collection<String> excludes) {
        this.configuration = configuration;
        this.resourceResolver = resourceResolver;
        this.domainPolicy = domainPolicy;
        this.deadlineMs = deadlineMs;
        this.excludes = excludes == null || excludes.isEmpty()
                ? Collections.emptySet()
                : Collections.unmodifiableSet(new java.util.LinkedHashSet<>(excludes));
    }

    @Override
    public ResolvedConfiguration getConfiguration() {
        return this.configuration;
    }

    @Override
    public ResourceResolver getResourceResolver() {
        return this.resourceResolver;
    }

    @Override
    public boolean timeExceeded() {
        return System.currentTimeMillis() > this.deadlineMs;
    }

    @Override
    public boolean acceptComponent(int depth) {
        if (this.timeExceeded()) {
            return false;
        }
        if (depth > this.configuration.getMarkdownMaxComponentDepth()) {
            return false;
        }
        if (this.components >= this.configuration.getMarkdownMaxComponents()) {
            return false;
        }
        ++this.components;
        return true;
    }

    @Override
    public boolean acceptReference() {
        if (this.references >= this.configuration.getMarkdownMaxReferences()) {
            return false;
        }
        ++this.references;
        return true;
    }

    @Override
    public Optional<String> toPublicUrl(String absolutePath) {
        String path = ResourceUtil.normalize(StringUtils.trimToEmpty(absolutePath));
        if (path == null || !path.startsWith("/") || path.contains("://")) {
            return Optional.empty();
        }
        boolean dam = path.startsWith("/content/dam/");
        boolean content = path.startsWith("/content/");
        if (!dam && !content) {
            return Optional.empty();
        }
        String root = ProjectResolverImpl.normalizeRoot(this.configuration.getProjectRoot());
        if (content && !dam && !ProjectResolverImpl.isUnder(path, root)) {
            return Optional.empty();
        }
        return this.domainPolicy.publicOrigin(this.resourceResolver, this.configuration).map(origin -> origin + path);
    }

    @Override
    public String imageRef(String publicUrl) {
        String url = StringUtils.trimToEmpty(publicUrl);
        return imageUrlToId.computeIfAbsent(url, u -> {
            String id = "image" + imageDefinitions.size();
            imageDefinitions.put(id, u);
            return id;
        });
    }

    @Override
    public Map<String, String> imageDefinitions() {
        return Collections.unmodifiableMap(imageDefinitions);
    }

    @Override
    public void skipped(String resourceType, String reason) {
        LOG.debug("Markdown skip type={} reason={}", resourceType, reason);
        if ("max references".equals(reason) || "unsafe image path".equals(reason)) {
            LOG.error("Markdown skip type={} reason={}", resourceType, reason);
        }
    }

    @Override
    public boolean isExcluded(Resource resource) {
        return MarkdownExcludeSupport.isExcluded(resource, excludes);
    }
}

