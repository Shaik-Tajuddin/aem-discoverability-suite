package com.aem.discoverability.core.geo.markdown.models;

import java.util.Map;
import java.util.Optional;

import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ResourceResolver;

import com.aem.discoverability.core.seo.sitemap.api.ResolvedConfiguration;

public interface MarkdownContext {
    ResolvedConfiguration getConfiguration();

    ResourceResolver getResourceResolver();

    boolean timeExceeded();

    boolean acceptComponent(int depth);

    boolean acceptReference();

    Optional<String> toPublicUrl(String absolutePath);

    /**
     * Registers a public image URL and returns its reference id ({@code image0}, {@code image1}, …).
     * Same URL reuses the same id.
     */
    String imageRef(String publicUrl);

    /** Ordered image reference definitions collected during generation (id → public URL). */
    Map<String, String> imageDefinitions();

    void skipped(String resourceType, String reason);

    /** True when the resource matches the page exclude list (node name or {@code components/<name>}). */
    boolean isExcluded(Resource resource);
}

