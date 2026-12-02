package com.aem.discoverability.core.geo.markdown.services.impl;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.jcr.Binary;

import org.apache.commons.lang3.StringUtils;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ResourceUtil;
import org.apache.sling.api.resource.ValueMap;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.aem.discoverability.core.geo.markdown.extractors.ComponentExtractor;
import com.aem.discoverability.core.geo.markdown.extractors.ComponentExtractorRegistry;
import com.aem.discoverability.core.geo.markdown.models.MarkdownContext;
import com.aem.discoverability.core.geo.markdown.models.MarkdownContextImpl;
import com.aem.discoverability.core.geo.markdown.services.PageMarkdownGenerator;
import com.aem.discoverability.core.geo.markdown.util.ExtractorSupport;
import com.aem.discoverability.core.geo.markdown.util.MarkdownExcludeSupport;
import com.aem.discoverability.core.seo.robots.api.DomainPolicy;
import com.aem.discoverability.core.seo.sitemap.api.CanonicalUrlService;
import com.aem.discoverability.core.seo.sitemap.api.DiscoverabilityPageProperties;
import com.aem.discoverability.core.seo.sitemap.api.PageEligibilityService;
import com.aem.discoverability.core.seo.sitemap.api.ResolvedConfiguration;
import com.day.cq.dam.api.Asset;
import com.day.cq.dam.api.Rendition;
import com.day.cq.wcm.api.Page;

@Component(service = PageMarkdownGenerator.class)
public class PageMarkdownGeneratorImpl implements PageMarkdownGenerator {

    private static final Logger LOG = LoggerFactory.getLogger(PageMarkdownGeneratorImpl.class);

    @Reference
    private PageEligibilityService pageEligibilityService;

    @Reference
    private CanonicalUrlService canonicalUrlService;

    @Reference
    private ComponentExtractorRegistry extractorRegistry;

    @Reference
    private DomainPolicy domainPolicy;

    @Override
    public Optional<String> generate(Page page, ResolvedConfiguration configuration) {
        LOG.debug("PageMarkdownGeneratorImpl enter");
        if (page == null || configuration == null || !configuration.isMarkdownEnabled()) {
            return Optional.empty();
        }
        if (!pageEligibilityService.evaluate(page, configuration).isEligible()) {
            return Optional.empty();
        }
        ValueMap props = page.getProperties();
        if (!flag(props, DiscoverabilityPageProperties.MARKDOWN_ENABLED, false)) {
            return Optional.empty();
        }
        Resource content = page.getContentResource();
        if (content == null) {
            return Optional.empty();
        }

        String damOverride = StringUtils.trimToEmpty(
                props.get(DiscoverabilityPageProperties.MARKDOWN_DAM_OVERRIDE, ""));
        if (StringUtils.isNotBlank(damOverride)) {
            return readDamOverride(content, damOverride, configuration.getMaxOutputBytes());
        }

        Set<String> excludes = MarkdownExcludeSupport.excludesFrom(props);
        long deadline = System.currentTimeMillis() + Math.max(1L, configuration.getTimeoutMs());
        MarkdownContextImpl context = new MarkdownContextImpl(
                configuration, content.getResourceResolver(), domainPolicy, deadline, excludes);
        StringBuilder md = new StringBuilder();
        // Always emit canonical YAML front matter for auto-gen (DAM override returns earlier).
        appendFrontMatter(md, page, configuration);
        if (flag(props, DiscoverabilityPageProperties.MARKDOWN_INCLUDE_METADATA, false)) {
            appendAsciiMetadataTable(md, page);
        }
        walk(content, context, 0, md);
        if (context.timeExceeded()) {
            LOG.error("Markdown generation timed out for {}", page.getPath());
            return Optional.empty();
        }
        // Catch-all: any leftover inline images from extractors → reference style.
        rewriteInlineImagesToRefs(md, context);
        appendImageDefinitions(md, context);
        String body = md.toString().trim() + "\n";
        if (body.getBytes(StandardCharsets.UTF_8).length > configuration.getMaxOutputBytes()) {
            LOG.warn("Markdown output exceeds max bytes for {}", page.getPath());
            return Optional.empty();
        }
        return Optional.of(body);
    }

    private static final Pattern INLINE_IMAGE = Pattern.compile("!\\[([^\\]]*)]\\((https?://[^)\\s]+)\\)");

    private static void rewriteInlineImagesToRefs(StringBuilder md, MarkdownContextImpl context) {
        Matcher matcher = INLINE_IMAGE.matcher(md);
        if (!matcher.find()) {
            return;
        }
        StringBuffer rewritten = new StringBuffer();
        do {
            String id = context.imageRef(matcher.group(2));
            matcher.appendReplacement(rewritten, Matcher.quoteReplacement("![][" + id + "]"));
        } while (matcher.find());
        matcher.appendTail(rewritten);
        md.setLength(0);
        md.append(rewritten);
    }

    private static void appendImageDefinitions(StringBuilder md, MarkdownContextImpl context) {
        Map<String, String> images = context.imageDefinitions();
        if (images.isEmpty()) {
            return;
        }
        if (md.length() > 0 && md.charAt(md.length() - 1) != '\n') {
            md.append('\n');
        }
        md.append('\n');
        for (Map.Entry<String, String> entry : images.entrySet()) {
            md.append('[').append(entry.getKey()).append("]: ").append(entry.getValue()).append('\n');
        }
    }

    private Optional<String> readDamOverride(Resource pageContent, String damPath, long maxBytes) {
        String normalized = ResourceUtil.normalize(StringUtils.trimToEmpty(damPath));
        if (normalized == null || !normalized.startsWith("/content/dam/")) {
            LOG.warn("Markdown DAM override rejected (not under /content/dam): {}", damPath);
            return Optional.empty();
        }
        Resource assetResource = pageContent.getResourceResolver().getResource(normalized);
        if (assetResource == null) {
            LOG.warn("Markdown DAM override missing: {}", normalized);
            return Optional.empty();
        }
        byte[] bytes = readAssetBytes(assetResource);
        if (bytes == null) {
            LOG.warn("Markdown DAM override unreadable: {}", normalized);
            return Optional.empty();
        }
        if ((long) bytes.length > maxBytes) {
            LOG.warn("Markdown DAM override exceeds max bytes: {}", normalized);
            return Optional.empty();
        }
        return Optional.of(new String(bytes, StandardCharsets.UTF_8));
    }

    private static byte[] readAssetBytes(Resource assetResource) {
        Asset asset = assetResource.adaptTo(Asset.class);
        if (asset != null) {
            Rendition original = asset.getOriginal();
            if (original != null) {
                byte[] fromStream = readStream(original.getStream());
                if (fromStream != null) {
                    return fromStream;
                }
            }
        }
        Resource data = assetResource.getChild("jcr:content/renditions/original/jcr:content");
        if (data == null) {
            data = assetResource.getChild("jcr:content");
        }
        if (data == null) {
            return null;
        }
        byte[] fromStream = readStream(data.adaptTo(InputStream.class));
        if (fromStream != null) {
            return fromStream;
        }
        Object raw = data.getValueMap().get("jcr:data");
        if (raw instanceof byte[]) {
            return (byte[]) raw;
        }
        if (raw instanceof Binary) {
            try (InputStream in = ((Binary) raw).getStream()) {
                return in == null ? null : in.readAllBytes();
            } catch (Exception e) {
                LOG.error("Operation failed", e);
                return null;
            }
        }
        return null;
    }

    private static byte[] readStream(InputStream stream) {
        if (stream == null) {
            return null;
        }
        try (InputStream in = stream) {
            return in.readAllBytes();
        } catch (IOException e) {
            LOG.error("Operation failed", e);
            return null;
        }
    }

    private void appendFrontMatter(StringBuilder md, Page page, ResolvedConfiguration configuration) {
        String title = StringUtils.defaultIfBlank(page.getTitle(), page.getName());
        String canonical = canonicalUrlService.resolve(page, configuration).orElse("");
        md.append("---\n");
        md.append("title: ").append(yamlScalar(title)).append('\n');
        md.append("canonical_url: ").append(yamlScalar(canonical)).append('\n');
        md.append("language: ").append(yamlScalar(languageTag(page))).append('\n');
        md.append("last_updated: ").append(yamlScalar(lastUpdated(page))).append('\n');
        md.append("---\n\n");
    }

    private static final int META_LABEL_WIDTH = 20;
    private static final int META_VALUE_WIDTH = 76;

    private static void appendAsciiMetadataTable(StringBuilder md, Page page) {
        String title = StringUtils.defaultIfBlank(page.getTitle(), page.getName());
        String description = StringUtils.trimToEmpty(page.getDescription());
        if (StringUtils.isBlank(description)) {
            description = StringUtils.trimToEmpty(page.getProperties().get("jcr:description", ""));
        }
        String outer = "+" + "-".repeat(META_LABEL_WIDTH + 1 + META_VALUE_WIDTH) + "+";
        String split = "+" + "-".repeat(META_LABEL_WIDTH) + "+" + "-".repeat(META_VALUE_WIDTH) + "+";
        md.append(outer).append('\n');
        md.append('|').append(pad(" Metadata", META_LABEL_WIDTH + 1 + META_VALUE_WIDTH)).append("|\n");
        md.append(split).append('\n');
        appendMetaRow(md, "Title", title);
        md.append(split).append('\n');
        appendMetaRow(md, "Description", description);
        md.append(split).append("\n\n");
    }

    private static void appendMetaRow(StringBuilder md, String label, String value) {
        String[] lines = wrap(StringUtils.defaultString(value), META_VALUE_WIDTH);
        for (int i = 0; i < lines.length; i++) {
            String left = i == 0 ? pad(" " + label, META_LABEL_WIDTH) : " ".repeat(META_LABEL_WIDTH);
            md.append('|').append(left).append('|').append(pad(" " + lines[i], META_VALUE_WIDTH)).append("|\n");
        }
    }

    private static String pad(String text, int width) {
        if (text.length() >= width) {
            return text.substring(0, width);
        }
        return text + " ".repeat(width - text.length());
    }

    private static String[] wrap(String text, int width) {
        String cleaned = text.replace('\r', ' ').replace('\n', ' ').trim();
        if (cleaned.isEmpty()) {
            return new String[] { "" };
        }
        int inner = Math.max(1, width - 1);
        List<String> lines = new ArrayList<>();
        int i = 0;
        while (i < cleaned.length()) {
            int end = Math.min(i + inner, cleaned.length());
            if (end < cleaned.length()) {
                int space = cleaned.lastIndexOf(' ', end);
                if (space > i) {
                    end = space;
                }
            }
            lines.add(cleaned.substring(i, end).trim());
            i = end;
            while (i < cleaned.length() && cleaned.charAt(i) == ' ') {
                i++;
            }
        }
        return lines.isEmpty() ? new String[] { "" } : lines.toArray(String[]::new);
    }

    private static boolean flag(ValueMap props, String name, boolean defaultValue) {
        Object raw = props.get(name);
        if (raw == null) {
            return defaultValue;
        }
        if (raw instanceof Boolean) {
            return (Boolean) raw;
        }
        if (raw instanceof String) {
            return Boolean.parseBoolean((String) raw);
        }
        return props.get(name, defaultValue);
    }

    private static String languageTag(Page page) {
        Locale locale = page.getLanguage(false);
        if (locale == null || StringUtils.isBlank(locale.getLanguage())) {
            return "";
        }
        return locale.toLanguageTag();
    }

    private static String lastUpdated(Page page) {
        Calendar cal = page.getLastModified();
        if (cal == null) {
            return "";
        }
        Instant instant = cal.toInstant();
        return DateTimeFormatter.ISO_LOCAL_DATE.withZone(ZoneOffset.UTC).format(instant);
    }

    private static String yamlScalar(String value) {
        String v = value == null ? "" : value;
        if (v.isEmpty()) {
            return "\"\"";
        }
        boolean needsQuotes = v.indexOf(':') >= 0 || v.indexOf('#') >= 0 || v.indexOf('\n') >= 0
                || v.indexOf('\r') >= 0 || v.indexOf('"') >= 0 || v.indexOf('\'') >= 0
                || Character.isWhitespace(v.charAt(0))
                || Character.isWhitespace(v.charAt(v.length() - 1));
        if (!needsQuotes) {
            return v;
        }
        return '"' + v
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                + '"';
    }

    private void walk(Resource resource, MarkdownContext context, int depth, StringBuilder md) {
        walk(resource, context, depth, md, false, false);
    }

    /**
     * @param suppressStructure when true, skip Tabs/Carousel ASCII extract (already nested in a parent outline)
     * @param skipOwnedImages when true (under carousel), skip image extract — refs already in carousel ASCII
     */
    private void walk(Resource resource, MarkdownContext context, int depth, StringBuilder md,
            boolean suppressStructure, boolean skipOwnedImages) {
        if (context.timeExceeded()) {
            return;
        }
        for (Resource child : resource.getChildren()) {
            if (!context.acceptComponent(depth)) {
                return;
            }
            if (context.isExcluded(child)) {
                context.skipped(child.getResourceType(), "page exclude");
                continue;
            }
            String type = child.getResourceType();
            if (StringUtils.isBlank(type) || "cq/Page".equals(type)
                    || ExtractorSupport.isLayoutContainer(type)) {
                walk(child, context, depth + 1, md, suppressStructure, skipOwnedImages);
                continue;
            }
            Optional<ComponentExtractor> extractor = extractorRegistry.select(type);
            boolean isTabs = ExtractorSupport.matches(type, "tabs");
            boolean isCarousel = ExtractorSupport.matches(type, "carousel");
            boolean structure = isTabs || isCarousel;
            if (skipOwnedImages && ExtractorSupport.matches(type, "image")) {
                continue;
            }
            if (extractor.isPresent()) {
                if (!(suppressStructure && structure)) {
                    extractor.get().extract(child, context).ifPresent(md::append);
                }
            } else {
                context.skipped(type, "unsupported or ambiguous");
            }
            // Tabs own panel bodies in ASCII — do not walk children (avoids duplicate text).
            // Accordion emits titles only; walk children so nested/rich-text/excludes apply.
            if (isTabs && !(suppressStructure && structure)) {
                continue;
            }
            if (isCarousel && !(suppressStructure && structure)) {
                // Slide teasers still walk; images already referenced in carousel ASCII.
                walk(child, context, depth + 1, md, true, true);
                continue;
            }
            walk(child, context, depth + 1, md, suppressStructure || structure, skipOwnedImages);
        }
    }
}
