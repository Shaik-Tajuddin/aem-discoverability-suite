package com.aem.discoverability.core.geo.markdown.extractors;

import com.aem.discoverability.core.geo.markdown.models.MarkdownContext;
import com.aem.discoverability.core.geo.markdown.util.AsciiTabsDiagram;
import com.aem.discoverability.core.geo.markdown.util.ExtractorSupport;
import java.util.Optional;
import org.apache.sling.api.resource.Resource;
import org.osgi.service.component.annotations.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Emits a horizontal nested ASCII Tabs diagram (N panels). Owns tab content — page walk
 * does not re-extract children. Images use {@code ![][imageN]} refs.
 */
@Component(service = {ComponentExtractor.class})
public class TabsExtractor implements ComponentExtractor {
    private static final Logger LOG = LoggerFactory.getLogger(TabsExtractor.class);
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
        try {
            String ascii = AsciiTabsDiagram.render(component, context);
            if (ascii.isEmpty()) {
                LOG.debug("Tabs extract empty path={}", component.getPath());
                return Optional.empty();
            }
            LOG.debug("Tabs extract path={} bytes={}", component.getPath(), ascii.length());
            return Optional.of(ascii);
        } catch (RuntimeException e) {
            LOG.error("Tabs extract failed path={}", component.getPath(), e);
            return Optional.empty();
        }
    }
}
