package com.aem.discoverability.core.geo.markdown.extractors;

import com.aem.discoverability.core.geo.markdown.models.MarkdownContext;
import com.aem.discoverability.core.geo.markdown.util.ExtractorSupport;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ValueMap;
import org.osgi.service.component.annotations.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component(service = {ComponentExtractor.class})
public class TeaserExtractor implements ComponentExtractor {
    private static final Logger LOG = LoggerFactory.getLogger(TeaserExtractor.class);
    @Override
    public boolean supports(String resourceType) {
        return ExtractorSupport.matches(resourceType, "teaser");
    }

    @Override
    public int rank() {
        return 100;
    }

    @Override
    public Optional<String> extract(Resource component, MarkdownContext context) {
        try {
            ValueMap props = component.getValueMap();
            StringBuilder md = new StringBuilder();
            String linkedPage = firstActionLink(component);
            if (StringUtils.isBlank(linkedPage)) {
                linkedPage = StringUtils.trimToEmpty(props.get("linkURL", ""));
            }
            Resource pageContent = pageContent(context, linkedPage);

            String title = ExtractorSupport.firstNonBlank(
                    props.get("jcr:title", ""),
                    props.get("title", ""),
                    fromPage(props, pageContent, "titleFromPage", "jcr:title"),
                    props.get("cq:panelTitle", ""));
            String description = ExtractorSupport.firstNonBlank(
                    props.get("jcr:description", ""),
                    props.get("description", ""),
                    fromPage(props, pageContent, "descriptionFromPage", "jcr:description"));
            String pretitle = props.get("pretitle", "");
            String fileReference = StringUtils.trimToEmpty(props.get("fileReference", ""));

            if (StringUtils.isNotBlank(fileReference)) {
                Optional<String> url = context.toPublicUrl(fileReference);
                if (url.isPresent() && context.acceptReference()) {
                    md.append("![][").append(context.imageRef(url.get())).append("]\n\n");
                }
            }
            if (StringUtils.isNotBlank(pretitle)) {
                md.append(ExtractorSupport.plainText(pretitle)).append("\n\n");
            }
            if (StringUtils.isNotBlank(title)) {
                md.append(ExtractorSupport.heading(3, title));
            }
            if (StringUtils.isNotBlank(description)) {
                md.append(ExtractorSupport.plainText(description)).append("\n\n");
            }
            if (StringUtils.isNotBlank(linkedPage)) {
                String label = ExtractorSupport.plainText(title);
                context.toPublicUrl(linkedPage).ifPresent(url -> md.append("[")
                        .append(ExtractorSupport.escapeMd(StringUtils.defaultIfBlank(label, "Learn more")))
                        .append("](").append(url).append(")\n\n"));
            }
            if (md.length() == 0) {
                LOG.debug("Teaser extract empty path={}", component.getPath());
                return Optional.empty();
            }
            return Optional.of(md.toString());
        } catch (RuntimeException e) {
            LOG.error("TeaserExtractor extract failed path={}", component.getPath(), e);
            return Optional.empty();
        }
    }

    private static String firstActionLink(Resource component) {
        Resource actions = component.getChild("actions");
        if (actions == null) {
            return "";
        }
        for (Resource item : actions.getChildren()) {
            String link = StringUtils.trimToEmpty(item.getValueMap().get("link", ""));
            if (StringUtils.isNotBlank(link)) {
                return link;
            }
        }
        return "";
    }

    private static Resource pageContent(MarkdownContext context, String pagePath) {
        if (StringUtils.isBlank(pagePath)) {
            return null;
        }
        Resource page = context.getResourceResolver().getResource(pagePath);
        return page != null ? page.getChild("jcr:content") : null;
    }

    private static String fromPage(ValueMap teaser, Resource pageContent, String flag, String prop) {
        if (pageContent == null || !teaser.get(flag, false)) {
            return "";
        }
        return pageContent.getValueMap().get(prop, "");
    }
}
