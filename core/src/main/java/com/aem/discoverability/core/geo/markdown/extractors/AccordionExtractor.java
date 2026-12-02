package com.aem.discoverability.core.geo.markdown.extractors;

import com.aem.discoverability.core.geo.markdown.models.MarkdownContext;
import com.aem.discoverability.core.geo.markdown.util.ExtractorSupport;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.apache.sling.api.resource.Resource;
import org.osgi.service.component.annotations.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Emits accordion panel titles only; panel bodies are owned by the normal tree walk
 * (so nested components, rich text, and page excludes apply).
 */
@Component(service = { ComponentExtractor.class })
public class AccordionExtractor implements ComponentExtractor {
    private static final Logger LOG = LoggerFactory.getLogger(AccordionExtractor.class);

    @Override
    public boolean supports(String resourceType) {
        return ExtractorSupport.matches(resourceType, "accordion");
    }

    @Override
    public int rank() {
        return 100;
    }

    @Override
    public Optional<String> extract(Resource component, MarkdownContext context) {
        try {
            StringBuilder md = new StringBuilder();
            for (Resource panel : component.getChildren()) {
                String title = ExtractorSupport.firstNonBlank(
                        panel.getValueMap().get("cq:panelTitle", ""),
                        panel.getValueMap().get("jcr:title", ""));
                if (StringUtils.isNotBlank(title)) {
                    md.append(ExtractorSupport.heading(3, title));
                }
            }
            if (md.length() == 0) {
                LOG.debug("Accordion extract empty path={}", component.getPath());
                return Optional.empty();
            }
            return Optional.of(md.toString());
        } catch (RuntimeException e) {
            LOG.error("AccordionExtractor extract failed path={}", component.getPath(), e);
            return Optional.empty();
        }
    }
}
