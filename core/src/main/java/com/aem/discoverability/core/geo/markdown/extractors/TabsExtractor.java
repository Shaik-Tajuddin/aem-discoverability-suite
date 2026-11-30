package com.aem.discoverability.core.geo.markdown.extractors;

import com.aem.discoverability.core.geo.markdown.models.MarkdownContext;
import com.aem.discoverability.core.geo.markdown.util.AsciiTabsDiagram;
import com.aem.discoverability.core.geo.markdown.util.ExtractorSupport;
import java.util.Optional;
import org.apache.sling.api.resource.Resource;
import org.osgi.service.component.annotations.Component;

/**
 * Emits a horizontal nested ASCII Tabs diagram (N panels). Owns tab content — page walk
 * does not re-extract children. Images use {@code ![][imageN]} refs.
 */
@Component(service = {ComponentExtractor.class})
public class TabsExtractor implements ComponentExtractor {
    @Override
    public boolean supports(String resourceType) {
        return ExtractorSupport.matches(resourceType, "tabs");
    }

    @Override
    public int rank() {
        return 100;
    }

    @Override
    public Optional<String> extract(Resource component, MarkdownContext context) {
        String ascii = AsciiTabsDiagram.render(component, context);
        return ascii.isEmpty() ? Optional.empty() : Optional.of(ascii);
    }
}
