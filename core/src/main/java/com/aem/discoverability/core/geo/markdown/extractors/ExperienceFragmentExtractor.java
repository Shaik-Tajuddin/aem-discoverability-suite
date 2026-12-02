package com.aem.discoverability.core.geo.markdown.extractors;

import com.aem.discoverability.core.geo.markdown.models.MarkdownContext;
import com.aem.discoverability.core.geo.markdown.util.ExtractorSupport;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ResourceUtil;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component(service = {ComponentExtractor.class})
public class ExperienceFragmentExtractor implements ComponentExtractor {
    private static final Logger LOG = LoggerFactory.getLogger(ExperienceFragmentExtractor.class);
    @Reference
    private ComponentExtractorRegistry registry;

    @Override
    public boolean supports(String resourceType) {
        return ExtractorSupport.matches(resourceType, "experiencefragment");
    }

    @Override
    public int rank() {
        return 100;
    }

    @Override
    public Optional<String> extract(Resource component, MarkdownContext context) {
        try {
            String path = ExtractorSupport.firstNonBlank(
                    component.getValueMap().get("fragmentVariationPath", ""),
                    component.getValueMap().get("fragmentPath", ""));
            String normalized = ResourceUtil.normalize(path);
            if (StringUtils.isBlank(path) || normalized == null || !normalized.startsWith("/content/")) {
                if (StringUtils.isNotBlank(path)) {
                    context.skipped(component.getResourceType(), "unsafe xf path");
                } else {
                    LOG.debug("XF extract empty path={} reason=no fragment path", component.getPath());
                }
                return Optional.empty();
            }
            if (!context.acceptReference()) {
                context.skipped(component.getResourceType(), "max references");
                return Optional.empty();
            }
            Resource variation = context.getResourceResolver().getResource(normalized);
            if (variation == null) {
                context.skipped(component.getResourceType(), "xf missing");
                return Optional.empty();
            }
            Resource content = variation.getChild("jcr:content") != null ? variation.getChild("jcr:content") : variation;
            StringBuilder md = new StringBuilder();
            walk(content, context, 0, md, false, false);
            return md.length() == 0 ? Optional.empty() : Optional.of(md.toString());
        } catch (RuntimeException e) {
            LOG.error("ExperienceFragmentExtractor extract failed path={}", component.getPath(), e);
            return Optional.empty();
        }
    }

    private void walk(Resource resource, MarkdownContext context, int depth, StringBuilder md,
            boolean suppressStructure, boolean skipOwnedImages) {
        if (context.timeExceeded() || !context.acceptComponent(depth)) {
            return;
        }
        if (context.isExcluded(resource)) {
            context.skipped(resource.getResourceType(), "page exclude");
            return;
        }
        String type = resource.getResourceType();
        boolean isTabs = ExtractorSupport.matches(type, "tabs");
        boolean isCarousel = ExtractorSupport.matches(type, "carousel");
        boolean structure = isTabs || isCarousel;
        if (skipOwnedImages && ExtractorSupport.matches(type, "image")) {
            return;
        }
        if (StringUtils.isNotBlank(type) && !"cq/Page".equals(type) && !type.startsWith("cq/Page/")
                && !ExtractorSupport.isLayoutContainer(type)) {
            if (!(suppressStructure && structure)) {
                registry.select(type).flatMap(ex -> ex.extract(resource, context)).ifPresent(md::append);
            }
        }
        // Tabs own panel content in ASCII — do not re-walk children.
        // Accordion emits titles only; walk children for nested/rich-text/excludes.
        if (isTabs && !(suppressStructure && structure)) {
            return;
        }
        if (isCarousel && !(suppressStructure && structure)) {
            for (Resource child : resource.getChildren()) {
                walk(child, context, depth + 1, md, true, true);
            }
            return;
        }
        boolean nextSuppress = suppressStructure || structure;
        for (Resource child : resource.getChildren()) {
            walk(child, context, depth + 1, md, nextSuppress, skipOwnedImages);
        }
    }
}
