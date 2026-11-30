package com.aem.discoverability.core.geo.markdown.util;

/**
 * One page component entry for the Markdown exclude datasource.
 */
public final class ExcludableComponent {

    private final int level;
    private final String typeLabel;
    private final String preview;
    private final String relativePath;

    public ExcludableComponent(int level, String typeLabel, String preview, String relativePath) {
        this.level = level;
        this.typeLabel = typeLabel;
        this.preview = preview;
        this.relativePath = relativePath;
    }

    public int getLevel() {
        return level;
    }

    /** Component title as in the AEM content tree (e.g. {@code Title}, {@code Experience Fragment}). */
    public String getTypeLabel() {
        return typeLabel;
    }

    public String getPreview() {
        return preview;
    }

    /** Path under {@code jcr:content}, e.g. {@code root/container/teaser}. */
    public String getRelativePath() {
        return relativePath;
    }
}
