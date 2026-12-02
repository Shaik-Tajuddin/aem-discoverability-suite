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
public class ListExtractor
implements ComponentExtractor {
    private static final Logger LOG = LoggerFactory.getLogger(ListExtractor.class);
    @Override
    public boolean supports(String resourceType) {
        return ExtractorSupport.matches(resourceType, "list");
    }

    @Override
    public int rank() {
        return 100;
    }

    @Override
    public Optional<String> extract(Resource component, MarkdownContext context) {
        try {
            StringBuilder md = new StringBuilder();
            Resource items = component.getChild("items");
            Iterable<Resource> children = items != null ? items.getChildren() : component.getChildren();
            for (Resource child : children) {
                String text = ExtractorSupport.firstNonBlank((String)child.getValueMap().get("jcr:title", (Object)""), (String)child.getValueMap().get("text", (Object)""), (String)child.getValueMap().get("linkText", (Object)""));
                if ((text = ExtractorSupport.plainText(text)).isEmpty()) continue;
                md.append("- ").append(text).append('\n');
            }
            if (md.length() == 0) {
                LOG.debug("List extract empty path={}", component.getPath());
                return Optional.empty();
            }
            md.append('\n');
            return Optional.of(md.toString());
        } catch (RuntimeException e) {
            LOG.error("ListExtractor extract failed path={}", component.getPath(), e);
            return Optional.empty();
        }
}
}
