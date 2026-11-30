package com.aem.discoverability.core.seo.robots.services.impl;

import java.net.URI;
import java.util.Locale;
import java.util.Optional;

import org.apache.commons.lang3.StringUtils;
import org.apache.sling.api.resource.ResourceResolver;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.osgi.service.component.annotations.ReferenceCardinality;
import org.osgi.service.component.annotations.ReferencePolicyOption;

import com.aem.discoverability.core.seo.robots.api.DomainPolicy;
import com.aem.discoverability.core.seo.sitemap.api.ResolvedConfiguration;
import com.aem.discoverability.core.seo.sitemap.services.impl.ProjectResolverImpl;
import com.day.cq.commons.Externalizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Public origin from the optional AEM Externalizer only. Host header is never consulted.
 */
@Component(service = DomainPolicy.class)
public class DomainPolicyImpl implements DomainPolicy {
    private static final Logger LOG = LoggerFactory.getLogger(DomainPolicyImpl.class);

    @Reference(cardinality = ReferenceCardinality.OPTIONAL, policyOption = ReferencePolicyOption.GREEDY)
    private volatile Externalizer externalizer;

    @Override
    public Optional<String> publicOrigin(ResourceResolver resolver, ResolvedConfiguration configuration) {
        LOG.debug("DomainPolicyImpl enter");
        Externalizer current = externalizer;
        if (current == null || resolver == null || configuration == null) {
            return Optional.empty();
        }
        String root = ProjectResolverImpl.normalizeRoot(configuration.getProjectRoot());
        if (StringUtils.isBlank(root)) {
            return Optional.empty();
        }
        try {
            return normalizeOrigin(current.publishLink(resolver, root));
        } catch (RuntimeException ex) {
            LOG.error("Externalizer publishLink failed for {}", root, ex);
            return Optional.empty();
        }
    }

    static Optional<String> normalizeOrigin(String absoluteUrl) {
        String raw = StringUtils.trimToEmpty(absoluteUrl);
        if (raw.isEmpty()) {
            return Optional.empty();
        }
        try {
            URI uri = URI.create(raw);
            String scheme = uri.getScheme();
            if (scheme == null || uri.getHost() == null) {
                return Optional.empty();
            }
            String normalizedScheme = scheme.toLowerCase(Locale.ROOT);
            if (!"https".equals(normalizedScheme) && !"http".equals(normalizedScheme)) {
                return Optional.empty();
            }
            StringBuilder origin = new StringBuilder()
                    .append(normalizedScheme)
                    .append("://")
                    .append(uri.getHost().toLowerCase(Locale.ROOT));
            if (uri.getPort() > 0) {
                origin.append(':').append(uri.getPort());
            }
            return Optional.of(origin.toString());
        } catch (IllegalArgumentException ex) {
            LOG.error("Operation failed", ex);
            return Optional.empty();
        }
    }
}
