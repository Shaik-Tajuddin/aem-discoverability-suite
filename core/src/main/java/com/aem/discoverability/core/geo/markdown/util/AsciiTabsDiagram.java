package com.aem.discoverability.core.geo.markdown.util;

import com.aem.discoverability.core.geo.markdown.models.MarkdownContext;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ValueMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Horizontal nested ASCII diagram for Core Components Tabs — N panels side-by-side.
 * Full panel bodies live in the columns (page walk does not re-emit tab children).
 * Images use {@code ![][imageN]} refs (defs at page end).
 */
public final class AsciiTabsDiagram {
    private static final Logger LOG = LoggerFactory.getLogger(AsciiTabsDiagram.class);
    /**
     * Inner content width of each tab column.
     * Keep overall diagram under ~120 cols so browser {@code pre-wrap} does not wrap lines
     * (wrap destroys ASCII borders).
     */
    private static final int COL_INNER = 32;
    private static final int MAX_BLOCKS_PER_TAB = 40;
    private static final int MAX_DEPTH = 6;
    /** High enough for long CF itineraries; still bounded for runaway HTML. */
    private static final int MAX_TEXT_LINES = 200;

    private AsciiTabsDiagram() {
    }

    public static String render(Resource tabs) {
        return render(tabs, null);
    }

    public static String render(Resource tabs, MarkdownContext context) {
        List<Resource> panels = panelsOf(tabs);
        if (panels.isEmpty()) {
            LOG.debug("Tabs diagram empty (no panels) path={}", tabs != null ? tabs.getPath() : null);
            return "";
        }
        int colInner = COL_INNER;
        List<String> headers = new ArrayList<>();
        List<List<String>> inners = new ArrayList<>();
        int maxInner = 0;
        for (int i = 0; i < panels.size(); i++) {
            String[] built = buildTabInner(i, panels.get(i), colInner, context);
            headers.add(built[0]);
            List<String> inner = new ArrayList<>();
            for (int k = 1; k < built.length; k++) {
                inner.add(built[k]);
            }
            maxInner = Math.max(maxInner, inner.size());
            inners.add(inner);
        }
        // Equal-height tab boxes so side borders run full height (no gaps beside taller tabs).
        List<List<String>> columns = new ArrayList<>();
        for (int i = 0; i < panels.size(); i++) {
            List<String> inner = inners.get(i);
            while (inner.size() < maxInner) {
                inner.add("");
            }
            columns.add(boxFixed(headers.get(i), inner, colInner));
        }
        List<String> row = joinHorizontal(columns, "  ");
        List<String> framed = frame("Tabs (" + panels.size() + ")", row);
        StringBuilder sb = new StringBuilder();
        for (String line : framed) {
            sb.append(line).append('\n');
        }
        sb.append('\n');
        return sb.toString();
    }

    /** Returns header at [0], then inner content lines (not yet wrapped in the tab box). */
    private static String[] buildTabInner(int index, Resource panel, int colInner, MarkdownContext context) {
        String title = ExtractorSupport.panelLabel(panel);
        if (StringUtils.isBlank(title)) {
            title = "Panel";
        }
        String header = "Tab " + (index + 1) + ": " + title;
        List<String> inner = new ArrayList<>();
        inner.add(index == 0 ? "(visible by default)" : "(hidden until clicked)");
        List<Block> blocks = new ArrayList<>();
        String panelRt = panel.getResourceType();
        if (ExtractorSupport.isContentComponent(panelRt) && !ExtractorSupport.isLayoutContainer(panelRt)
                && !ExtractorSupport.isTabsOrCarousel(panelRt)) {
            blockFrom(panel, colInner - 4, context).ifPresent(blocks::add);
        }
        collectBlocks(panel, 0, blocks, colInner - 4, context);
        int count = 0;
        for (Block block : blocks) {
            if (count++ >= MAX_BLOCKS_PER_TAB) {
                inner.addAll(boxFixed("…", List.of("(" + (blocks.size() - MAX_BLOCKS_PER_TAB) + " more)"), colInner - 4));
                break;
            }
            inner.addAll(boxFixed(block.type, block.lines, colInner - 4));
        }
        if (blocks.isEmpty()) {
            inner.add("(empty)");
        }
        String[] out = new String[inner.size() + 1];
        out[0] = header;
        for (int i = 0; i < inner.size(); i++) {
            out[i + 1] = inner.get(i);
        }
        return out;
    }

    private static List<String> joinHorizontal(List<List<String>> columns, String gap) {
        int height = 0;
        List<Integer> widths = new ArrayList<>();
        for (List<String> col : columns) {
            height = Math.max(height, col.size());
            int w = 0;
            for (String line : col) {
                w = Math.max(w, displayLen(line));
            }
            widths.add(w);
        }
        List<List<String>> padded = new ArrayList<>();
        for (int c = 0; c < columns.size(); c++) {
            List<String> col = columns.get(c);
            int w = widths.get(c);
            List<String> p = new ArrayList<>();
            for (String line : col) {
                p.add(line + " ".repeat(Math.max(0, w - displayLen(line))));
            }
            // Columns are equal height after tab padding; keep borderful blank if needed.
            while (p.size() < height) {
                p.add("│" + " ".repeat(Math.max(0, w - 2)) + "│");
            }
            padded.add(p);
        }
        List<String> rows = new ArrayList<>();
        for (int r = 0; r < height; r++) {
            StringBuilder row = new StringBuilder();
            for (int c = 0; c < padded.size(); c++) {
                if (c > 0) {
                    row.append(gap);
                }
                row.append(padded.get(c).get(r));
            }
            rows.add(row.toString());
        }
        return rows;
    }

    private static List<String> frame(String title, List<String> content) {
        int contentWidth = 0;
        for (String line : content) {
            contentWidth = Math.max(contentWidth, displayLen(line));
        }
        contentWidth = Math.max(contentWidth, displayLen(title) + 4);
        int inner = Math.max(24, contentWidth);
        List<String> out = new ArrayList<>();
        String titleBit = truncate(title, Math.max(8, inner - 4));
        out.add("┌" + "─".repeat(inner + 2) + "┐");
        out.add("│ " + titleBit + " ".repeat(Math.max(0, inner - displayLen(titleBit))) + " │");
        out.add("│ " + "─".repeat(inner) + " │");
        for (String line : content) {
            String cell = displayLen(line) > inner ? truncate(line, inner) : line;
            out.add("│ " + cell + " ".repeat(Math.max(0, inner - displayLen(cell))) + " │");
        }
        out.add("└" + "─".repeat(inner + 2) + "┘");
        return out;
    }

    private static List<Resource> panelsOf(Resource tabs) {
        List<Resource> panels = new ArrayList<>();
        if (tabs == null) {
            return panels;
        }
        for (Resource child : tabs.getChildren()) {
            if ("cq:responsive".equals(child.getName()) || "actions".equals(child.getName())) {
                continue;
            }
            String rt = child.getResourceType();
            if (ExtractorSupport.isLayoutContainer(rt) && StringUtils.isBlank(ExtractorSupport.panelLabel(child))) {
                for (Resource grand : child.getChildren()) {
                    if (StringUtils.isNotBlank(ExtractorSupport.panelLabel(grand))
                            || ExtractorSupport.isContentComponent(grand.getResourceType())) {
                        panels.add(grand);
                    }
                }
                continue;
            }
            if (StringUtils.isNotBlank(ExtractorSupport.panelLabel(child))
                    || ExtractorSupport.isContentComponent(rt)
                    || ExtractorSupport.isLayoutContainer(rt)) {
                panels.add(child);
            }
        }
        return panels;
    }

    private static void collectBlocks(Resource node, int depth, List<Block> out, int textWidth,
            MarkdownContext context) {
        if (node == null || depth > MAX_DEPTH || out.size() >= MAX_BLOCKS_PER_TAB) {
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
            if (ExtractorSupport.isLayoutContainer(rt) || !ExtractorSupport.isContentComponent(rt)) {
                collectBlocks(child, depth, out, textWidth, context);
                continue;
            }
            if (ExtractorSupport.isTabsOrCarousel(rt)) {
                String kind = ExtractorSupport.matches(rt, "tabs") ? "Tabs" : "Carousel";
                List<String> titles = ExtractorSupport.panelTitles(child);
                List<String> lines = new ArrayList<>();
                if (titles.isEmpty()) {
                    lines.add("(nested " + kind.toLowerCase(Locale.ROOT) + ")");
                } else {
                    for (int i = 0; i < titles.size(); i++) {
                        lines.addAll(wrapLines((i + 1) + ". " + titles.get(i), textWidth));
                    }
                }
                out.add(new Block(kind, lines));
                continue;
            }
            blockFrom(child, textWidth, context).ifPresent(out::add);
            // Nested images under CF/teaser/layout (e.g. CF paragraph embeds).
            if (ExtractorSupport.matches(rt, "teaser")
                    || ExtractorSupport.matches(rt, "contentfragment")
                    || ExtractorSupport.isLayoutContainer(rt)) {
                collectBlocks(child, depth + 1, out, textWidth, context);
            }
        }
    }

    private static Optional<Block> blockFrom(Resource component, int textWidth, MarkdownContext context) {
        if (context != null && context.isExcluded(component)) {
            return Optional.empty();
        }
        String rt = component.getResourceType();
        ValueMap vm = component.getValueMap();
        if (ExtractorSupport.matches(rt, "text")) {
            String text = ExtractorSupport.richTextToMarkdown(vm.get("text", ""));
            text = StringUtils.replace(StringUtils.replace(text, "**", ""), "*", "");
            if (text.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(new Block("Text", wrapParagraphs(text, textWidth)));
        }
        if (ExtractorSupport.matches(rt, "image")) {
            List<String> lines = imageRefLines(vm, textWidth, context);
            return lines.isEmpty() ? Optional.empty() : Optional.of(new Block("Image", lines));
        }
        if (ExtractorSupport.matches(rt, "teaser")) {
            List<String> lines = new ArrayList<>();
            String title = ExtractorSupport.plainText(ExtractorSupport.firstNonBlank(
                    vm.get("jcr:title", ""), vm.get("title", ""), vm.get("cq:panelTitle", "")));
            if (StringUtils.isNotBlank(title)) {
                lines.addAll(wrapLines(title, textWidth));
            }
            String desc = ExtractorSupport.richTextToMarkdown(ExtractorSupport.firstNonBlank(
                    vm.get("jcr:description", ""), vm.get("description", "")));
            if (StringUtils.isNotBlank(desc)) {
                lines.addAll(wrapParagraphs(desc, textWidth));
            }
            lines.addAll(imageRefLines(vm, textWidth, context));
            if (lines.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(new Block("Teaser", lines));
        }
        if (ExtractorSupport.matches(rt, "contentfragment") || ExtractorSupport.matches(rt, "contentfragmentlist")) {
            List<String> lines = new ArrayList<>();
            String body = cfBody(component, context);
            // Strip md emphasis — inside ASCII boxes it only burns width / looks noisy.
            body = StringUtils.replace(body, "**", "");
            body = StringUtils.replace(body, "*", "");
            if (StringUtils.isNotBlank(body)) {
                lines.addAll(wrapParagraphs(body, textWidth));
            }
            if (lines.isEmpty()) {
                String fp = vm.get("fragmentPath", "");
                if (StringUtils.isNotBlank(fp)) {
                    lines.add(fp.substring(fp.lastIndexOf('/') + 1));
                } else {
                    lines.add("(content fragment)");
                }
            }
            return Optional.of(new Block("Content Fragment", lines));
        }
        if (ExtractorSupport.matches(rt, "title")) {
            String t = ExtractorSupport.plainText(ExtractorSupport.firstNonBlank(
                    vm.get("jcr:title", ""), vm.get("title", "")));
            if (t.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(new Block("Title", wrapLines(t, textWidth)));
        }
        if (ExtractorSupport.isLayoutContainer(rt)) {
            return Optional.empty();
        }
        String label = ExtractorSupport.plainText(ExtractorSupport.firstNonBlank(
                vm.get("jcr:title", ""), vm.get("title", ""), vm.get("cq:panelTitle", "")));
        if (StringUtils.isBlank(label)) {
            return Optional.empty();
        }
        return Optional.of(new Block(capitalize(typeName(rt)), wrapLines(label, textWidth)));
    }

    /** Prefer fragment element HTML (paragraph-aware); fall back to component {@code text}. */
    private static String cfBody(Resource component, MarkdownContext context) {
        ValueMap vm = component.getValueMap();
        List<String> elements = elementNames(vm.get("elementNames"));
        String fragmentPath = StringUtils.trimToEmpty(vm.get("fragmentPath", ""));
        String normalizedFragment = org.apache.sling.api.resource.ResourceUtil.normalize(fragmentPath);
        if (context != null && StringUtils.isNotBlank(fragmentPath)
                && normalizedFragment != null && normalizedFragment.startsWith("/content/dam/")
                && !elements.isEmpty()) {
            Resource master = context.getResourceResolver()
                    .getResource(normalizedFragment + "/jcr:content/data/master");
            if (master != null) {
                ValueMap data = master.getValueMap();
                StringBuilder sb = new StringBuilder();
                for (String el : elements) {
                    String html = data.get(el, "");
                    if (StringUtils.isBlank(html)) {
                        continue;
                    }
                    String md = ExtractorSupport.richTextToMarkdown(html);
                    if (StringUtils.isBlank(md)) {
                        continue;
                    }
                    if (sb.length() > 0) {
                        sb.append("\n\n");
                    }
                    sb.append(md);
                }
                if (sb.length() > 0) {
                    return sb.toString();
                }
            }
        }
        return ExtractorSupport.richTextToMarkdown(vm.get("text", ""));
    }

    private static List<String> elementNames(Object raw) {
        List<String> out = new ArrayList<>();
        if (raw instanceof String[]) {
            for (String n : (String[]) raw) {
                if (StringUtils.isNotBlank(n)) {
                    out.add(n.trim());
                }
            }
        } else if (raw instanceof String && StringUtils.isNotBlank((String) raw)) {
            out.add(((String) raw).trim());
        }
        return out;
    }

    private static List<String> imageRefLines(ValueMap vm, int textWidth, MarkdownContext context) {
        List<String> lines = new ArrayList<>();
        String file = StringUtils.trimToEmpty(vm.get("fileReference", ""));
        if (StringUtils.isBlank(file) || context == null) {
            return lines;
        }
        Optional<String> url = context.toPublicUrl(file);
        if (url.isEmpty() || !context.acceptReference()) {
            return lines;
        }
        String id = context.imageRef(url.get());
        lines.add("![][" + id + "]");
        String alt = ExtractorSupport.plainText(ExtractorSupport.firstNonBlank(
                vm.get("alt", ""), vm.get("jcr:title", "")));
        if (StringUtils.isNotBlank(alt)) {
            lines.addAll(wrapLines("alt: \"" + alt + "\"", textWidth));
        }
        return lines;
    }

    /**
     * Fixed-width box. All sides are {@code w + 4} characters:
     * {@code │ } + cell({@code w}) + {@code  │}.
     * shortcut: title row used to be 2 chars short (w+2), which broke nested borders.
     */
    private static List<String> boxFixed(String title, List<String> content, int inner) {
        int w = Math.max(12, inner);
        List<String> out = new ArrayList<>();
        String titleBit = truncate(title, Math.max(6, w - 4));
        // ┌─ title ──…─┐  → inside length w+2, total line w+4 (matches content/bottom)
        int titleDashes = Math.max(0, (w + 2) - 3 - displayLen(titleBit));
        out.add("┌─ " + titleBit + " " + "─".repeat(titleDashes) + "┐");
        for (String line : content) {
            for (String wrapped : line.split("\n", -1)) {
                String cell = displayLen(wrapped) > w ? truncate(wrapped, w) : wrapped;
                out.add("│ " + cell + " ".repeat(Math.max(0, w - displayLen(cell))) + " │");
            }
        }
        out.add("└" + "─".repeat(w + 2) + "┘");
        return out;
    }

    private static List<String> wrapParagraphs(String text, int width) {
        if (StringUtils.isBlank(text)) {
            return Collections.emptyList();
        }
        List<String> lines = new ArrayList<>();
        String[] paras = text.split("\n", -1);
        for (int i = 0; i < paras.length; i++) {
            String para = paras[i].trim();
            if (para.isEmpty()) {
                if (!lines.isEmpty() && !lines.get(lines.size() - 1).isEmpty()) {
                    lines.add("");
                }
                continue;
            }
            lines.addAll(wrapLines(para, width));
        }
        while (!lines.isEmpty() && lines.get(lines.size() - 1).isEmpty()) {
            lines.remove(lines.size() - 1);
        }
        return lines;
    }

    private static List<String> wrapLines(String text, int width) {
        if (width < 8) {
            width = 8;
        }
        List<String> lines = new ArrayList<>();
        String remaining = text.trim();
        while (!remaining.isEmpty() && lines.size() < MAX_TEXT_LINES) {
            if (remaining.length() <= width) {
                lines.add(remaining);
                break;
            }
            int breakAt = remaining.lastIndexOf(' ', width);
            if (breakAt < width / 2) {
                breakAt = width;
            }
            lines.add(remaining.substring(0, breakAt).trim());
            remaining = remaining.substring(breakAt).trim();
        }
        if (!remaining.isEmpty() && lines.size() >= MAX_TEXT_LINES) {
            String last = lines.get(lines.size() - 1);
            lines.set(lines.size() - 1, truncate(last, Math.max(1, width - 1)));
        }
        return lines.isEmpty() ? Collections.emptyList() : lines;
    }

    private static String fileName(String path) {
        if (StringUtils.isBlank(path)) {
            return "";
        }
        int slash = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
        return slash >= 0 ? path.substring(slash + 1) : path;
    }

    private static String typeName(String resourceType) {
        if (StringUtils.isBlank(resourceType) || !resourceType.contains("/components/")) {
            return "";
        }
        String rest = resourceType.substring(resourceType.lastIndexOf("/components/") + "/components/".length());
        int slash = rest.indexOf('/');
        return slash < 0 ? rest : rest.substring(0, slash);
    }

    private static String capitalize(String s) {
        if (StringUtils.isBlank(s)) {
            return s;
        }
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static int displayLen(String s) {
        return s == null ? 0 : s.length();
    }

    private static String truncate(String s, int max) {
        if (s == null || s.length() <= max) {
            return s == null ? "" : s;
        }
        if (max <= 1) {
            return "…";
        }
        return s.substring(0, max - 1) + "…";
    }

    private static final class Block {
        final String type;
        final List<String> lines;

        Block(String type, List<String> lines) {
            this.type = type;
            this.lines = lines;
        }
    }
}
