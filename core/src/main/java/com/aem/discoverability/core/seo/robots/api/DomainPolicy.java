package com.aem.discoverability.core.seo.robots.api;

import java.util.Optional;

import org.apache.sling.api.resource.ResourceResolver;

import com.aem.discoverability.core.seo.sitemap.api.ResolvedConfiguration;

/**
 * Public origin derived from the optional AEM Externalizer only.
 */
public interface DomainPolicy {

    /**
     * Public origin ({@code scheme://host[:port]}) derived from
     * {@code Externalizer.publishLink(resolver, projectRoot)}. Empty when no Externalizer
     * is available or it yields no usable absolute http(s) URL. Never from Host header.
     */
    Optional<String> publicOrigin(ResourceResolver resolver, ResolvedConfiguration configuration);
}
