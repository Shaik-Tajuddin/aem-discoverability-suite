package com.aem.discoverability.core.seo.robots.services;

import org.apache.sling.api.resource.ResourceResolver;

import com.aem.discoverability.core.seo.sitemap.api.ResolvedConfiguration;

public interface RobotsGenerator {
    public String generate(ResourceResolver resolver, ResolvedConfiguration configuration);
}

