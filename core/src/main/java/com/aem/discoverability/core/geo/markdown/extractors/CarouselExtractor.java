package com.aem.discoverability.core.geo.markdown.extractors;

import com.aem.discoverability.core.geo.markdown.models.MarkdownContext;
import com.aem.discoverability.core.geo.markdown.util.ExtractorSupport;
import java.util.Optional;
import org.apache.sling.api.resource.Resource;
import org.osgi.service.component.annotations.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Emits an ASCII carousel outline. Image slides use {@code ![][imageN]} (defs at page end);
 * those images are not re-extracted while walking slide children.
 */
@Component(service = {ComponentExtractor.class})
public class CarouselExtractor implements ComponentExtractor {
    private static final Logger LOG = LoggerFactory.getLogger(CarouselExtractor.class);
    @Override
    public boolean supports(String resourceType) {
        return ExtractorSupport.matches(resourceType, "carousel");
    }

    @Override
    public int rank() {
        return 100;
    }

    @Override
    public Optional<String> extract(Resource component, MarkdownContext context) {
        try {
            String ascii = ExtractorSupport.asciiStructure("Carousel", component, context);
            if (ascii.isEmpty()) {
                LOG.debug("Carousel extract empty path={}", component.getPath());
                return Optional.empty();
            }
            LOG.debug("Carousel extract path={} bytes={}", component.getPath(), ascii.length());
            return Optional.of(ascii);
        } catch (RuntimeException e) {
            LOG.error("Carousel extract failed path={}", component.getPath(), e);
            return Optional.empty();
        }
    }
}
