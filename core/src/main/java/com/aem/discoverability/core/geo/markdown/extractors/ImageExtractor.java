package com.aem.discoverability.core.geo.markdown.extractors;

import com.aem.discoverability.core.geo.markdown.models.MarkdownContext;
import com.aem.discoverability.core.geo.markdown.util.ExtractorSupport;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.apache.sling.api.resource.Resource;
import org.osgi.service.component.annotations.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component(service = { ComponentExtractor.class })
public class ImageExtractor implements ComponentExtractor {
    private static final Logger LOG = LoggerFactory.getLogger(ImageExtractor.class);

    @Override
    public boolean supports(String resourceType) {
        return ExtractorSupport.matches(resourceType, "image");
    }

    @Override
    public int rank() {
        return 100;
    }

    @Override
    public Optional<String> extract(Resource component, MarkdownContext context) {
        try {
            String ref = ExtractorSupport.imageMarkdownRef(component, context);
            if (StringUtils.isBlank(ref)) {
                LOG.debug("Image extract skipped path={} reason=unsafe or budget", component.getPath());
                context.skipped(component.getResourceType(), "unsafe image path");
                return Optional.empty();
            }
            return Optional.of(ref + "\n\n");
        } catch (RuntimeException e) {
            LOG.error("ImageExtractor extract failed path={}", component.getPath(), e);
            return Optional.empty();
        }
    }
}
