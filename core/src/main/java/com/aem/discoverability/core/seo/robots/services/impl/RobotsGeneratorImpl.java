package com.aem.discoverability.core.seo.robots.services.impl;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.apache.commons.lang3.StringUtils;
import org.apache.sling.api.resource.ResourceResolver;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

import com.aem.discoverability.core.seo.robots.api.DomainPolicy;
import com.aem.discoverability.core.seo.robots.services.RobotsGenerator;
import com.aem.discoverability.core.seo.sitemap.api.ResolvedConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component(service = RobotsGenerator.class)
public class RobotsGeneratorImpl implements RobotsGenerator {
    private static final Logger LOG = LoggerFactory.getLogger(RobotsGeneratorImpl.class);

    @Reference
    private DomainPolicy domainPolicy;

    @Override
    public String generate(ResourceResolver resolver, ResolvedConfiguration configuration) {
        LOG.debug("RobotsGeneratorImpl enter");
        if (configuration == null || !configuration.isRobotsEnabled()) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        List<String> agents = configuration.getRobotsUserAgents();
        if (agents.isEmpty()) {
            agents = List.of("*");
        }
        boolean emittedUa = false;
        for (String agent : agents) {
            String ua = sanitizeUserAgent(agent);
            if (ua.isEmpty()) {
                continue;
            }
            emittedUa = true;
            out.append("User-agent: ").append(ua).append('\n');
            appendRules(out, "Allow", configuration.getRobotsAllowRules());
            appendRules(out, "Disallow", configuration.getRobotsDisallowRules());
            out.append('\n');
        }
        // Fail closed: no User-agent groups ⇒ empty body (servlet 404), not allow-all 200.
        if (!emittedUa) {
            return "";
        }
        appendSitemapLines(out, resolver, configuration);
        return out.toString().trim() + "\n";
    }

    private void appendSitemapLines(StringBuilder out, ResourceResolver resolver, ResolvedConfiguration configuration) {
        Optional<String> origin = domainPolicy.publicOrigin(resolver, configuration);
        if (origin.isEmpty()) {
            return;
        }
        boolean emitted = false;
        for (String candidate : configuration.getRobotsManualSitemapUrls()) {
            Optional<String> url = validateManualSitemapUrl(candidate, origin.get());
            if (url.isPresent()) {
                out.append("Sitemap: ").append(url.get()).append('\n');
                emitted = true;
            }
        }
        if (!emitted && configuration.isSitemapEnabled()) {
            out.append("Sitemap: ").append(origin.get()).append("/sitemap.xml\n");
        }
    }

    /** Returns the trimmed user-agent token, or empty when blank or containing line breaks. */
    static String sanitizeUserAgent(String value) {
        String trimmed = StringUtils.trimToEmpty(value);
        if (trimmed.isEmpty() || containsLineBreak(trimmed)) {
            return "";
        }
        return trimmed;
    }

    /** Returns the trimmed path rule, or empty when blank, containing line breaks, or ':'. */
    static String sanitizePath(String value) {
        String trimmed = StringUtils.trimToEmpty(value);
        if (trimmed.isEmpty() || containsLineBreak(trimmed) || trimmed.indexOf(':') >= 0) {
            return "";
        }
        return trimmed;
    }

    private static boolean containsLineBreak(String value) {
        return value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0;
    }

    static Optional<String> validateManualSitemapUrl(String candidate, String allowedOrigin) {
        String raw = StringUtils.trimToEmpty(candidate);
        if (raw.isEmpty()) {
            return Optional.empty();
        }
        try {
            URI uri = URI.create(raw);
            if (uri.getScheme() == null || uri.getHost() == null) {
                return Optional.empty();
            }
            String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
            if (!"https".equals(scheme) && !"http".equals(scheme)) {
                return Optional.empty();
            }
            URI allowed = URI.create(allowedOrigin);
            if (!uri.getHost().equalsIgnoreCase(allowed.getHost())) {
                return Optional.empty();
            }
            return Optional.of(raw);
        } catch (IllegalArgumentException ex) {
            LOG.error("Operation failed", ex);
            return Optional.empty();
        }
    }

    private static void appendRules(StringBuilder out, String directive, List<String> rules) {
        for (String rule : rules) {
            String path = sanitizePath(rule);
            if (path.isEmpty()) {
                continue;
            }
            out.append(directive).append(": ").append(path).append('\n');
        }
    }
}
