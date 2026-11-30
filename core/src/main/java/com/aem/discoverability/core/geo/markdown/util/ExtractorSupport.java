package com.aem.discoverability.core.geo.markdown.util;

import com.aem.discoverability.core.geo.markdown.models.MarkdownContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;
import org.apache.sling.api.resource.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ExtractorSupport {
    private static final Logger LOG = LoggerFactory.getLogger(ExtractorSupport.class);
    private static final Pattern TAGS = Pattern.compile("<[^>]+>");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final int ASCII_MAX_WIDTH = 78;
    private static final int ASCII_MAX_DEPTH = 6;

    private ExtractorSupport() {
    }

    public static boolean matches(String resourceType, String componentName) {
        if (StringUtils.isBlank((CharSequence) resourceType) || StringUtils.isBlank((CharSequence) componentName)) {
            return false;
        }
        String rt = resourceType;
        // Proxied site types (wknd/components/text), suite types, and Core Component versioned paths.
        return rt.equals("discoverability/components/" + componentName)
                || rt.endsWith("/components/" + componentName)
                || rt.endsWith("/components/" + componentName + "/v1/" + componentName)
                || rt.endsWith("/components/" + componentName + "/v2/" + componentName)
                || rt.endsWith("/components/" + componentName + "/v3/" + componentName);
    }

    public static boolean isTabsOrCarousel(String resourceType) {
        return matches(resourceType, "tabs") || matches(resourceType, "carousel");
    }

    public static boolean isLayoutContainer(String resourceType) {
        return matches(resourceType, "container")
                || matches(resourceType, "responsivegrid")
                || matches(resourceType, "layout-container")
                || matches(resourceType, "grid"); // dam/cfm/components/grid inside CF tab items
    }

    public static String plainText(String htmlOrText) {
        if (StringUtils.isBlank((CharSequence) htmlOrText)) {
            return "";
        }
        // Decode entities before stripping tags so authored &lt;script&gt; cannot reappear as tags.
        String decoded = decodeBasicEntities(htmlOrText);
        String noTags = TAGS.matcher(decoded).replaceAll(" ");
        return WHITESPACE.matcher(noTags).replaceAll(" ").trim();
    }

    /**
     * HTML → markdown-ish plain text keeping paragraph breaks (and {@code <b>}/{@code <strong>} as {@code **}).
     */
    public static String richTextToMarkdown(String htmlOrText) {
        if (StringUtils.isBlank((CharSequence) htmlOrText)) {
            return "";
        }
        String s = decodeBasicEntities(htmlOrText);
        s = s.replaceAll("(?i)<br\\s*/?>", "\n");
        s = s.replaceAll("(?i)</p\\s*>", "\n\n");
        s = s.replaceAll("(?i)<p[^>]*>", "");
        s = s.replaceAll("(?i)</h[1-6]\\s*>", "\n\n");
        s = s.replaceAll("(?i)<h[1-6][^>]*>", "");
        s = s.replaceAll("(?i)</li\\s*>", "\n");
        s = s.replaceAll("(?i)<li[^>]*>", "- ");
        s = s.replaceAll("(?i)</?(ul|ol)[^>]*>", "\n");
        s = s.replaceAll("(?i)</?(strong|b)>", "**");
        s = s.replaceAll("(?i)</?(em|i)>", "*");
        s = TAGS.matcher(s).replaceAll("");
        s = s.replaceAll("[ \\t]+", " ");
        s = s.replaceAll(" *\n *", "\n");
        s = s.replaceAll("\n{3,}", "\n\n");
        return s.trim();
    }

    private static String decodeBasicEntities(String raw) {
        return raw.replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"");
    }

    public static String escapeMd(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        return text.replace("\\", "\\\\").replace("[", "\\[").replace("]", "\\]");
    }

    public static String heading(int level, String text) {
        int capped = Math.min(6, Math.max(1, level));
        String body = ExtractorSupport.plainText(text);
        if (body.isEmpty()) {
            return "";
        }
        return "#".repeat(capped) + " " + body + "\n\n";
    }

    public static String normalizeType(String type) {
        return StringUtils.trimToEmpty((String) type).toLowerCase(Locale.ROOT);
    }

    public static String firstNonBlank(String... values) {
        if (values == null) {
            return "";
        }
        for (String value : values) {
            if (!StringUtils.isNotBlank((CharSequence) value)) {
                continue;
            }
            return value;
        }
        return "";
    }

    /** Panel labels from Core Components tabs/carousel/accordion children (`cq:panelTitle`). */
    public static List<String> panelTitles(Resource container) {
        List<String> titles = new ArrayList<>();
        if (container == null) {
            return titles;
        }
        for (Resource child : container.getChildren()) {
            if ("cq:responsive".equals(child.getName()) || StringUtils.isBlank(child.getResourceType())) {
                continue;
            }
            String title = panelLabel(child);
            if (StringUtils.isNotBlank(title)) {
                titles.add(title);
            }
        }
        return titles;
    }

    public static String panelLabel(Resource panel) {
        return plainText(firstNonBlank(
                panel.getValueMap().get("cq:panelTitle", ""),
                panel.getValueMap().get("jcr:title", ""),
                panel.getValueMap().get("title", "")));
    }

    /**
     * ASCII outline for tabs/carousel including nested components under each panel.
     * <pre>
     * +---------- Tabs -----------+
     * | Overview
     * |   contentfragment
     * | Itinerary
     * |   Carousel
     * |     Slide A
     * |     Slide B
     * +---------------------------+
     * </pre>
     */
    public static String asciiStructure(String kind, Resource container) {
        return asciiStructure(kind, container, null);
    }

    /** ASCII outline; image slides use {@code ![][imageN]} when {@code context} is provided. */
    public static String asciiStructure(String kind, Resource container, MarkdownContext context) {
        List<String> lines = new ArrayList<>();
        collectStructureLines(container, kind, 0, lines, context);
        if (lines.isEmpty()) {
            LOG.debug("ASCII structure empty kind={} path={}", kind,
                    container != null ? container.getPath() : null);
            return "";
        }
        // drop the root kind line's children-only: first lines are panel rows; kind is box title
        return renderAsciiBox(kind, lines);
    }

    /** @deprecated use {@link #asciiStructure(String, Resource)} for nested support */
    public static String asciiStructure(String kind, List<String> items) {
        if (items == null || items.isEmpty()) {
            return "";
        }
        return renderAsciiBox(kind, items);
    }

    private static void collectStructureLines(Resource container, String kind, int depth, List<String> lines,
            MarkdownContext context) {
        if (container == null || depth > ASCII_MAX_DEPTH) {
            return;
        }
        for (Resource child : container.getChildren()) {
            if ("cq:responsive".equals(child.getName()) || "actions".equals(child.getName())) {
                continue;
            }
            if (context != null && context.isExcluded(child)) {
                continue;
            }
            String rt = child.getResourceType();
            if (!isContentComponent(rt) && !isLayoutContainer(rt)) {
                collectStructureLines(child, kind, depth, lines, context);
                continue;
            }
            if (isLayoutContainer(rt)) {
                // flatten layout wrappers; keep panel title if authored on the container
                String layoutPanel = panelLabel(child);
                if (StringUtils.isNotBlank(layoutPanel)) {
                    lines.add(indent(depth) + layoutPanel);
                    collectNestedContent(child, depth + 1, lines, context);
                } else {
                    collectStructureLines(child, kind, depth, lines, context);
                }
                continue;
            }
            String panel = panelLabel(child);
            if (StringUtils.isNotBlank(panel)) {
                lines.add(indent(depth) + panel);
                // Titled image slides still need the image ref (fileReference is on the panel).
                if (matches(rt, "image")) {
                    String ref = imageMarkdownRef(child, context);
                    if (StringUtils.isNotBlank(ref)) {
                        lines.add(indent(depth + 1) + ref);
                    }
                }
                collectNestedContent(child, depth + 1, lines, context);
            } else if (isContentComponent(rt)) {
                // Untitled slide/panel (common for image-only carousel items)
                String label = componentOutlineLabel(child, context);
                if (StringUtils.isNotBlank(label)) {
                    lines.add(indent(depth) + label);
                }
                collectNestedContent(child, depth + 1, lines, context);
            } else {
                collectNestedContent(child, depth, lines, context);
            }
        }
    }

    private static void collectNestedContent(Resource node, int depth, List<String> lines,
            MarkdownContext context) {
        if (node == null || depth > ASCII_MAX_DEPTH) {
            return;
        }
        for (Resource child : node.getChildren()) {
            if ("cq:responsive".equals(child.getName()) || "actions".equals(child.getName())) {
                continue;
            }
            if (context != null && context.isExcluded(child)) {
                continue;
            }
            String rt = child.getResourceType();
            if (!isContentComponent(rt)) {
                // unstructured wrappers (e.g. teaser actions) — descend without a label
                collectNestedContent(child, depth, lines, context);
                continue;
            }
            if (isLayoutContainer(rt)) {
                collectNestedContent(child, depth, lines, context);
                continue;
            }
            if (isTabsOrCarousel(rt)) {
                String nestedKind = matches(rt, "tabs") ? "Tabs" : "Carousel";
                lines.add(indent(depth) + nestedKind);
                collectStructureLines(child, nestedKind, depth + 1, lines, context);
                continue;
            }
            String label = componentOutlineLabel(child, context);
            if (StringUtils.isNotBlank(label)) {
                lines.add(indent(depth) + label);
            }
            if (hasPanelChildren(child)) {
                collectStructureLines(child, "", depth + 1, lines, context);
            }
        }
    }

    /** Real components only — Sling falls back to {@code nt:unstructured} for many nodes. */
    public static boolean isContentComponent(String resourceType) {
        if (StringUtils.isBlank(resourceType)) {
            return false;
        }
        if (resourceType.startsWith("nt:") || resourceType.startsWith("rep:")) {
            return false;
        }
        return resourceType.contains("/components/") || resourceType.startsWith("discoverability/");
    }

    private static boolean hasPanelChildren(Resource resource) {
        for (Resource child : resource.getChildren()) {
            if (StringUtils.isNotBlank(panelLabel(child))) {
                return true;
            }
        }
        return false;
    }

    private static String componentOutlineLabel(Resource component, MarkdownContext context) {
        if (matches(component.getResourceType(), "image")) {
            String ref = imageMarkdownRef(component, context);
            if (StringUtils.isNotBlank(ref)) {
                return ref;
            }
        }
        String titled = plainText(firstNonBlank(
                component.getValueMap().get("jcr:title", ""),
                component.getValueMap().get("title", ""),
                component.getValueMap().get("cq:panelTitle", "")));
        String typeName = componentTypeName(component.getResourceType());
        if (StringUtils.isNotBlank(titled)) {
            return titled;
        }
        return typeName;
    }

    /** {@code ![][imageN]} when a public URL resolves and reference budget allows; otherwise empty. */
    public static String imageMarkdownRef(Resource component, MarkdownContext context) {
        if (component == null || context == null) {
            return "";
        }
        String file = StringUtils.trimToEmpty(component.getValueMap().get("fileReference", ""));
        if (StringUtils.isBlank(file)) {
            return "";
        }
        Optional<String> url = context.toPublicUrl(file);
        if (!url.isPresent() || !context.acceptReference()) {
            return "";
        }
        return "![][" + context.imageRef(url.get()) + "]";
    }

    private static String componentTypeName(String resourceType) {
        if (StringUtils.isBlank(resourceType)) {
            return "";
        }
        String rt = resourceType;
        int v = rt.lastIndexOf("/v");
        if (v > 0 && rt.indexOf('/', v + 1) > 0) {
            // .../tabs/v1/tabs → tabs
            return rt.substring(rt.lastIndexOf('/') + 1);
        }
        int c = rt.lastIndexOf("/components/");
        if (c >= 0) {
            String rest = rt.substring(c + "/components/".length());
            int slash = rest.indexOf('/');
            return slash < 0 ? rest : rest.substring(0, slash);
        }
        return rt.substring(rt.lastIndexOf('/') + 1);
    }

    private static String indent(int depth) {
        return "  ".repeat(Math.max(0, depth));
    }

    private static String renderAsciiBox(String kind, List<String> items) {
        String label = StringUtils.defaultIfBlank(kind, "Structure").trim();
        int inner = Math.min(ASCII_MAX_WIDTH - 2, Math.max(label.length() + 4,
                items.stream().mapToInt(String::length).max().orElse(0) + 2));
        String rule = "+" + "-".repeat(inner) + "+";
        String heading = padCentered(" " + label + " ", inner, '-');
        StringBuilder sb = new StringBuilder();
        sb.append('+').append(heading).append("+\n");
        for (String item : items) {
            String line = treeCell(item);
            if (line.length() > inner) {
                line = line.substring(0, inner);
            }
            sb.append('|').append(line).append(" ".repeat(Math.max(0, inner - line.length()))).append("|\n");
        }
        sb.append(rule).append("\n\n");
        return sb.toString();
    }

    /** Keep tree indent; strip tags on the label only. */
    private static String treeCell(String item) {
        String raw = item == null ? "" : item.replace('\r', ' ').replace('\n', ' ');
        int i = 0;
        while (i < raw.length() && raw.charAt(i) == ' ') {
            i++;
        }
        return " " + raw.substring(0, i) + plainText(raw.substring(i));
    }

    private static String padCentered(String text, int width, char fill) {
        if (text.length() >= width) {
            return text.substring(0, width);
        }
        int left = (width - text.length()) / 2;
        int right = width - text.length() - left;
        return String.valueOf(fill).repeat(left) + text + String.valueOf(fill).repeat(right);
    }
}
