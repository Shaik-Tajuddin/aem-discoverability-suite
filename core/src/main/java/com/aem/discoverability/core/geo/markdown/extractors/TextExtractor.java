package com.aem.discoverability.core.geo.markdown.extractors;

import com.aem.discoverability.core.geo.markdown.extractors.ComponentExtractor;
import com.aem.discoverability.core.geo.markdown.models.MarkdownContext;
import com.aem.discoverability.core.geo.markdown.util.ExtractorSupport;
import java.util.Optional;
import org.apache.sling.api.resource.Resource;
import org.osgi.service.component.annotations.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component(service={ComponentExtractor.class})
public class TextExtractor
implements ComponentExtractor {
    private static final Logger LOG = LoggerFactory.getLogger(TextExtractor.class);
    @Override
    public boolean supports(String resourceType) {
        return ExtractorSupport.matches(resourceType, "text");
    }

    @Override
    public int rank() {
        return 100;
    }

    @Override
    public Optional<String> extract(Resource component, MarkdownContext context) {
        try {
            String text = ExtractorSupport.richTextToMarkdown(
                    component.getValueMap().get("text", ""));
            if (text.isEmpty()) {
                LOG.debug("Text extract empty path={}", component.getPath());
                return Optional.empty();
            }
            return Optional.of(text + "\n\n");
        } catch (RuntimeException e) {
            LOG.error("TextExtractor extract failed path={}", component.getPath(), e);
            return Optional.empty();
        }
}
}
