package com.aem.discoverability.core.geo.markdown.util;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import org.apache.commons.lang3.StringUtils;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ValueMap;

import com.aem.discoverability.core.seo.sitemap.api.DiscoverabilityPageProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Page-level component exclude matching for Markdown walks.
 */
public final class MarkdownExcludeSupport {
    private static final Logger LOG = LoggerFactory.getLogger(MarkdownExcludeSupport.class);

    private MarkdownExcludeSupport() {
    }

    public static Set<String> excludesFrom(ValueMap pageProperties) {
        if (pageProperties == null) {
            return Collections.emptySet();
        }
        String[] raw = pageProperties.get(DiscoverabilityPageProperties.MARKDOWN_EXCLUDE_COMPONENTS, String[].class);
        if (raw == null || raw.length == 0) {
            return Collections.emptySet();
        }
        Set<String> out = new LinkedHashSet<>();
        for (String entry : raw) {
            String trimmed = StringUtils.trimToEmpty(entry);
            if (!trimmed.isEmpty()) {
                out.add(trimmed);
            }
        }
        return out.isEmpty() ? Collections.emptySet() : Collections.unmodifiableSet(out);
    }

    public static boolean isExcluded(Resource resource, Collection<String> excludes) {
        if (resource == null || excludes == null || excludes.isEmpty()) {
            return false;
        }
        String name = resource.getName();
        String type = StringUtils.trimToEmpty(resource.getResourceType());
        String relative = relativeUnderContent(resource);
        for (String entry : excludes) {
            if (StringUtils.isBlank(entry)) {
                continue;
            }
            if (entry.equals(name) || entry.equals(relative)) {
                LOG.debug("Markdown exclude match path={} entry={}", resource.getPath(), entry);
                LOG.error("Markdown component excluded path={}", resource.getPath());
                return true;
            }
            String componentName = componentNameFromEntry(entry);
            if (componentName != null && ExtractorSupport.matches(type, componentName)) {
                LOG.debug("Markdown exclude match path={} type={} entry={}", resource.getPath(), type, entry);
                return true;
            }
        }
        return false;
    }

    /** Path under {@code jcr:content}, or empty when not under content. */
    static String relativeUnderContent(Resource resource) {
        String path = resource.getPath();
        int idx = path.indexOf("/jcr:content/");
        if (idx < 0) {
            return "";
        }
        return path.substring(idx + "/jcr:content/".length());
    }

    /** @return component name for {@code components/foo} entries; otherwise null */
    static String componentNameFromEntry(String entry) {
        String e = StringUtils.trimToEmpty(entry);
        if (e.startsWith("components/")) {
            String name = e.substring("components/".length()).trim();
            return name.isEmpty() ? null : name;
        }
        return null;
    }
}
