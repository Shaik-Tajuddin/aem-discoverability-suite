package com.aem.discoverability.core.geo.markdown.extractors;

import com.aem.discoverability.core.geo.markdown.models.MarkdownContext;
import com.aem.discoverability.core.geo.markdown.util.ExtractorSupport;
import java.util.Optional;
import org.apache.sling.api.resource.Resource;
import org.osgi.service.component.annotations.Component;

/**
 * Emits an ASCII carousel outline. Image slides use {@code ![][imageN]} (defs at page end);
 * those images are not re-extracted while walking slide children.
 */
@Component(service = {ComponentExtractor.class})
public class CarouselExtractor implements ComponentExtractor {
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
        String ascii = ExtractorSupport.asciiStructure("Carousel", component, context);
        return ascii.isEmpty() ? Optional.empty() : Optional.of(ascii);
    }
}
