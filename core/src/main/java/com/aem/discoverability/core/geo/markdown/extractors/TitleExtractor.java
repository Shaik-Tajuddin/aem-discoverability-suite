package com.aem.discoverability.core.geo.markdown.extractors;

import com.aem.discoverability.core.geo.markdown.models.MarkdownContext;
import com.aem.discoverability.core.geo.markdown.util.ExtractorSupport;
import java.util.Optional;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ValueMap;
import org.osgi.service.component.annotations.Component;

@Component(service = {ComponentExtractor.class})
public class TitleExtractor implements ComponentExtractor {
    @Override
    public boolean supports(String resourceType) {
        return ExtractorSupport.matches(resourceType, "title");
    }

    @Override
    public int rank() {
        return 100;
    }

    @Override
    public Optional<String> extract(Resource component, MarkdownContext context) {
        ValueMap props = component.getValueMap();
        // Core Components Title: blank jcr:title → current page title.
        String title = ExtractorSupport.firstNonBlank(
                props.get("jcr:title", ""),
                props.get("title", ""),
                pageTitle(component));
        // Core Components default type is h1 when unset.
        String type = ExtractorSupport.normalizeType(props.get("type", "h1"));
        int level = 1;
        if (type.matches("h[1-6]")) {
            level = type.charAt(1) - '0';
        }
        String md = ExtractorSupport.heading(level, title);
        return md.isEmpty() ? Optional.empty() : Optional.of(md);
    }

    private static String pageTitle(Resource component) {
        Resource r = component;
        while (r != null) {
            if ("jcr:content".equals(r.getName())) {
                ValueMap vm = r.getValueMap();
                return ExtractorSupport.firstNonBlank(vm.get("jcr:title", ""), vm.get("pageTitle", ""));
            }
            r = r.getParent();
        }
        return "";
    }
}
