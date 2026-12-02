package com.aem.discoverability.core.geo.markdown.util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import org.apache.commons.lang3.StringUtils;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ResourceResolver;
import org.apache.sling.api.resource.ValueMap;

import com.day.cq.wcm.api.Page;
import com.day.cq.wcm.api.PageManager;
import com.day.cq.wcm.api.components.Component;
import com.day.cq.wcm.api.components.ComponentManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Walks a page (or {@code jcr:content}) and collects typed components for the exclude dropdown.
 */
public final class MarkdownExcludableComponentCollector {
    private static final Logger LOG = LoggerFactory.getLogger(MarkdownExcludableComponentCollector.class);

    private static final int MAX_ITEMS = 200;
    static final int PREVIEW_MAX = 40;

    private MarkdownExcludableComponentCollector() {
    }

    public static List<ExcludableComponent> collect(Resource pageOrContent) {
        Resource content = resolveContent(pageOrContent);
        if (content == null) {
            LOG.error("Markdown exclude collect: missing jcr:content");
            return Collections.emptyList();
        }
        List<ExcludableComponent> out = new ArrayList<>();
        walk(content, "", 0, out, content.getResourceResolver());
        LOG.debug("Markdown exclude datasource items={} for {}", out.size(), content.getPath());
        return Collections.unmodifiableList(out);
    }

    private static Resource resolveContent(Resource pageOrContent) {
        if (pageOrContent == null) {
            return null;
        }
        if ("jcr:content".equals(pageOrContent.getName())) {
            return pageOrContent;
        }
        Resource content = pageOrContent.getChild("jcr:content");
        return content != null ? content : pageOrContent;
    }

    private static void walk(Resource resource, String parentRel, int level, List<ExcludableComponent> out,
            ResourceResolver resolver) {
        if (out.size() >= MAX_ITEMS || level > 40) {
            return;
        }
        for (Resource child : resource.getChildren()) {
            if (out.size() >= MAX_ITEMS) {
                return;
            }
            // Skip AEM layout/system nodes (e.g. cq:responsive under XF) — they are nt:unstructured noise.
            if (isSkippedNode(child.getName())) {
                continue;
            }
            String type = StringUtils.trimToEmpty(child.getResourceType());
            String rel = parentRel.isEmpty() ? child.getName() : parentRel + "/" + child.getName();
            boolean listed = false;
            if (isListableType(type)) {
                out.add(new ExcludableComponent(
                        level,
                        typeLabel(child, type, resolver),
                        preview(child, type, resolver),
                        rel));
                listed = true;
            }
            // XF / CF are leaves in the content tree — do not list nested unstructured children.
            if (listed && isFragmentLeaf(type)) {
                continue;
            }
            walk(child, rel, level + 1, out, resolver);
        }
    }

    private static boolean isSkippedNode(String name) {
        return StringUtils.isBlank(name)
                || name.startsWith("cq:")
                || name.startsWith("rep:")
                || name.equals("jcr:content");
    }

    private static boolean isListableType(String type) {
        return StringUtils.isNotBlank(type)
                && !"cq/Page".equals(type)
                && !type.startsWith("cq/Page/");
    }

    private static boolean isFragmentLeaf(String type) {
        return ExtractorSupport.matches(type, "experiencefragment")
                || ExtractorSupport.matches(type, "contentfragment");
    }

    static String typeLabel(Resource component, String resourceType, ResourceResolver resolver) {
        if (resolver != null) {
            ComponentManager cm = resolver.adaptTo(ComponentManager.class);
            if (cm != null) {
                Component def = cm.getComponentOfResource(component);
                if (def != null && StringUtils.isNotBlank(def.getTitle())) {
                    return def.getTitle();
                }
            }
        }
        return humanizeType(componentName(resourceType));
    }

    public static String humanizeType(String slug) {
        String key = StringUtils.defaultString(slug).toLowerCase(Locale.ROOT);
        switch (key) {
            case "experiencefragment":
                return "Experience Fragment";
            case "contentfragment":
                return "Content Fragment";
            case "responsivegrid":
                return "Layout Container";
            case "languagenavigation":
                return "Language Navigation";
            default:
                if (key.isEmpty()) {
                    return "";
                }
                return Character.toUpperCase(key.charAt(0)) + key.substring(1);
        }
    }

    static String preview(Resource component, String resourceType, ResourceResolver resolver) {
        String typeFallback = humanizeType(componentName(resourceType));
        ValueMap vm = component.getValueMap();
        String fromProps = firstNonBlank(
                vm.get("jcr:title", ""),
                vm.get("cq:panelTitle", ""),
                vm.get("alt", ""),
                vm.get("pretitle", ""),
                plainSnippet(vm.get("text", "")),
                plainSnippet(vm.get("description", "")),
                fileName(vm.get("fileReference", "")),
                fragmentPreview(vm, resolver));
        return truncate(StringUtils.defaultIfBlank(fromProps, typeFallback), PREVIEW_MAX);
    }

    /**
     * Prefer the XF/CF page title (e.g. {@code Kumar Selveraj}); fall back to a humanized folder name
     * under the variation path — never the bare {@code master} node name.
     */
    private static String fragmentPreview(ValueMap vm, ResourceResolver resolver) {
        String path = firstNonBlank(
                vm.get("fragmentVariationPath", ""),
                vm.get("fragmentPath", ""));
        if (path.isEmpty()) {
            return "";
        }
        if (resolver != null) {
            Resource variation = resolver.getResource(path);
            if (variation != null) {
                PageManager pageManager = resolver.adaptTo(PageManager.class);
                if (pageManager != null) {
                    Page page = pageManager.getContainingPage(variation);
                    if (page != null && StringUtils.isNotBlank(page.getTitle())) {
                        return page.getTitle();
                    }
                }
                Resource parent = variation.getParent();
                if (parent != null && !"experience-fragments".equals(parent.getName())) {
                    return humanizeNodeName(parent.getName());
                }
            }
        }
        // /.../kumar-selveraj/master → Kumar Selveraj
        int slash = path.lastIndexOf('/');
        if (slash > 0) {
            String leaf = path.substring(slash + 1);
            if ("master".equals(leaf) || leaf.startsWith("master")) {
                String parentPath = path.substring(0, slash);
                int pslash = parentPath.lastIndexOf('/');
                if (pslash >= 0) {
                    return humanizeNodeName(parentPath.substring(pslash + 1));
                }
            }
            return humanizeNodeName(leaf);
        }
        return path;
    }

    static String humanizeNodeName(String name) {
        String raw = StringUtils.trimToEmpty(name).replace('_', '-');
        if (raw.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (String part : raw.split("-")) {
            if (part.isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) {
                sb.append(part.substring(1));
            }
        }
        return sb.toString();
    }

    static String componentName(String resourceType) {
        String type = StringUtils.trimToEmpty(resourceType);
        if (type.isEmpty()) {
            return "";
        }
        int slash = type.lastIndexOf('/');
        return slash >= 0 ? type.substring(slash + 1) : type;
    }

    static String truncate(String value, int max) {
        String v = StringUtils.defaultString(value);
        if (v.length() <= max) {
            return v;
        }
        if (max <= 3) {
            return v.substring(0, max);
        }
        return v.substring(0, max - 3) + "...";
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return "";
        }
        for (String value : values) {
            if (StringUtils.isNotBlank(value)) {
                return value;
            }
        }
        return "";
    }

    private static String plainSnippet(String htmlOrText) {
        if (StringUtils.isBlank(htmlOrText)) {
            return "";
        }
        return htmlOrText.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
    }

    private static String fileName(String path) {
        String p = StringUtils.trimToEmpty(path);
        if (p.isEmpty()) {
            return "";
        }
        int slash = p.lastIndexOf('/');
        return slash >= 0 ? p.substring(slash + 1) : p;
    }
}
