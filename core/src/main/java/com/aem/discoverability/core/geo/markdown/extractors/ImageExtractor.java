package com.aem.discoverability.core.geo.markdown.extractors;

import com.aem.discoverability.core.geo.markdown.extractors.ComponentExtractor;
import com.aem.discoverability.core.geo.markdown.models.MarkdownContext;
import com.aem.discoverability.core.geo.markdown.util.ExtractorSupport;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ValueMap;
import org.osgi.service.component.annotations.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component(service={ComponentExtractor.class})
public class ImageExtractor
implements ComponentExtractor {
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
            if (!context.acceptReference()) {
                context.skipped(component.getResourceType(), "max references");
                return Optional.empty();
            }
            ValueMap props = component.getValueMap();
            String file = StringUtils.trimToEmpty((String)((String)props.get("fileReference", (Object)"")));
            Optional<String> url = context.toPublicUrl(file);
            if (url.isEmpty()) {
                LOG.debug("Image extract skipped path={} reason=unsafe image path", component.getPath());
                context.skipped(component.getResourceType(), "unsafe image path");
                return Optional.empty();
            }
            String id = context.imageRef(url.get());
            // Reference-style image; URL definitions are appended at end of page output.
            return Optional.of("![][" + id + "]\n\n");
        } catch (RuntimeException e) {
            LOG.error("ImageExtractor extract failed path={}", component.getPath(), e);
            return Optional.empty();
        }
}
}
