package com.aem.discoverability.core.seo.sitemap.api;

/**
 * Page {@code jcr:content} property contract for discoverability eligibility and canonical URLs.
 * <p>
 * Finalized in Phase 2 — keep generators reading only these names.
 */
public final class DiscoverabilityPageProperties {

    /** Boolean — when true, page is excluded from all suite outputs. */
    public static final String EXCLUDE = "discoverabilityExclude";

    /** Boolean — when true, page is treated as noindex for suite eligibility. */
    public static final String NO_INDEX = "discoverabilityNoIndex";

    /** String — optional absolute canonical URL override (AEM SEO convention). */
    public static final String CANONICAL_URL = "cq:canonicalUrl";

    /** String — redirect target; redirected pages are not eligible. */
    public static final String REDIRECT_TARGET = "cq:redirectTarget";

    /** Boolean — CUG enabled marker. */
    public static final String CUG_ENABLED = "cq:cugEnabled";

    /** String — optional llms.txt section title override (must match a configured section name). */
    public static final String LLMS_SECTION = "discoverabilityLlmsSection";

    /** Boolean — page must opt in before Markdown is generated (site CA Markdown must also be on). */
    public static final String MARKDOWN_ENABLED = "discoverabilityMarkdownEnabled";

    /** String — DAM path to a Markdown file that replaces generated output. */
    public static final String MARKDOWN_DAM_OVERRIDE = "discoverabilityMarkdownDamOverride";

    /**
     * String[] — component node names or {@code components/&lt;name&gt;} entries to skip
     * (matching node and descendants are omitted from Markdown).
     */
    public static final String MARKDOWN_EXCLUDE_COMPONENTS = "discoverabilityMarkdownExcludeComponents";

    /** Boolean — when true (default), Markdown starts with a title/description metadata block. */
    public static final String MARKDOWN_INCLUDE_METADATA = "discoverabilityMarkdownIncludeMetadata";

    private DiscoverabilityPageProperties() {
    }
}
