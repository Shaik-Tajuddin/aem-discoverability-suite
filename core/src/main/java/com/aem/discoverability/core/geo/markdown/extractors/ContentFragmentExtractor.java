package com.aem.discoverability.core.geo.markdown.extractors;

import com.adobe.cq.dam.cfm.ContentElement;
import com.adobe.cq.dam.cfm.ContentFragment;
import com.adobe.cq.dam.cfm.FragmentData;
import com.aem.discoverability.core.geo.markdown.models.MarkdownContext;
import com.aem.discoverability.core.geo.markdown.util.ExtractorSupport;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.jcr.RepositoryException;
import javax.jcr.Session;
import org.apache.commons.lang3.StringUtils;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ResourceUtil;
import org.apache.sling.api.resource.ValueMap;
import org.osgi.service.component.annotations.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component(service = {ComponentExtractor.class})
public class ContentFragmentExtractor implements ComponentExtractor {
    private static final Logger LOG = LoggerFactory.getLogger(ContentFragmentExtractor.class);
    private static final Set<String> TITLE_KEYS = Set.of("jcr:title", "title");
    private static final Set<String> SKIP_KEYS = Set.of(
            "jcr:primaryType", "jcr:mixinTypes", "sling:resourceType", "sling:resourceSuperType",
            "primaryImage");
    private static final List<String> DEFAULT_KEYS = List.of(
            "title", "jcr:title", "description", "jcr:description", "text", "main", "contentText",
            "activity", "adventureType", "tripLength", "groupSize", "difficulty", "price",
            "itinerary", "gearList");

    @Override
    public boolean supports(String resourceType) {
        return ExtractorSupport.matches(resourceType, "contentfragment");
    }

    @Override
    public int rank() {
        return 100;
    }

    @Override
    public Optional<String> extract(Resource component, MarkdownContext context) {
        ValueMap componentProps = component.getValueMap();
        String fragmentPath = StringUtils.trimToEmpty(componentProps.get("fragmentPath", ""));
        String normalizedFragment = ResourceUtil.normalize(fragmentPath);
        if (StringUtils.isNotBlank(fragmentPath)
                && (normalizedFragment == null || !normalizedFragment.startsWith("/content/dam/"))) {
            LOG.warn("CF fragmentPath rejected (not under /content/dam): {}", fragmentPath);
            context.skipped(component.getResourceType(), "unsafe fragment path");
            return Optional.empty();
        }
        if (!context.acceptReference()) {
            context.skipped(component.getResourceType(), "max references");
            return Optional.empty();
        }
        Resource fragment = StringUtils.isNotBlank(normalizedFragment)
                ? context.getResourceResolver().getResource(normalizedFragment)
                : null;
        Map<String, String> fields = loadFields(fragment, component);
        enrichTitleFromComponentText(fields, componentProps);
        List<String> elementFilter = elementNames(componentProps);
        List<String> keys = elementFilter.isEmpty() ? resolveKeys(fields) : elementFilter;
        StringBuilder md = new StringBuilder();
        for (String key : keys) {
            String plain = fields.getOrDefault(key, "");
            if (plain.isEmpty()) {
                continue;
            }
            if (TITLE_KEYS.contains(key)) {
                md.append(ExtractorSupport.heading(3, plain));
            } else {
                md.append(plain).append("\n\n");
            }
        }
        if (elementFilter.isEmpty()) {
            String image = fields.getOrDefault("primaryImage", "");
            if (StringUtils.isBlank(image) && fragment != null) {
                ValueMap master = Optional.ofNullable(fragment.getChild("jcr:content/data/master"))
                        .map(Resource::getValueMap)
                        .orElse(ValueMap.EMPTY);
                Object raw = master.entrySet().stream()
                        .filter(e -> "primaryImage".equals(e.getKey()))
                        .map(Map.Entry::getValue)
                        .findFirst()
                        .orElse(null);
                if (raw instanceof String) {
                    image = (String) raw;
                }
            }
            if (StringUtils.isNotBlank(image)) {
                Optional<String> url = context.toPublicUrl(image);
                if (url.isPresent() && context.acceptReference()) {
                    md.append("![][").append(context.imageRef(url.get())).append("]\n\n");
                }
            }
        }
        if (md.length() == 0) {
            LOG.debug("CF extract empty path={}", component.getPath());
            context.skipped(component.getResourceType(), "no approved CF fields");
            return Optional.empty();
        }
        return Optional.of(md.toString());
    }

    private static Map<String, String> loadFields(Resource fragment, Resource component) {
        Map<String, String> fields = new LinkedHashMap<>();
        enrichTitleFromJcr(fields, fragment);
        ContentFragment cf = fragment != null ? fragment.adaptTo(ContentFragment.class) : null;
        if (cf != null) {
            if (StringUtils.isNotBlank(cf.getTitle())) {
                fields.putIfAbsent("title", ExtractorSupport.plainText(cf.getTitle()));
            }
            if (StringUtils.isNotBlank(cf.getDescription())) {
                fields.putIfAbsent("description", ExtractorSupport.plainText(cf.getDescription()));
            }
            Iterator<ContentElement> elements = cf.getElements();
            while (elements.hasNext()) {
                ContentElement el = elements.next();
                String name = el.getName();
                String content = elementContent(el);
                if (StringUtils.isNotBlank(name) && StringUtils.isNotBlank(content)) {
                    fields.putIfAbsent(name, ExtractorSupport.richTextToMarkdown(content));
                }
            }
            if (!fields.isEmpty()) {
                return fields;
            }
        }
        Resource data = fragment != null ? fragment.getChild("jcr:content/data/master") : null;
        if (data == null) {
            data = component;
        }
        for (Map.Entry<String, Object> e : data.getValueMap().entrySet()) {
            String key = e.getKey();
            if (key == null || key.indexOf('@') >= 0 || SKIP_KEYS.contains(key)) {
                continue;
            }
            String plain = plainObject(e.getValue());
            if (!plain.isEmpty()) {
                fields.put(key, plain);
            }
        }
        return fields;
    }

    /** Direct JCR property read — Sling ValueMap aliases {@code title}→{@code jcr:title}. */
    private static void enrichTitleFromJcr(Map<String, String> fields, Resource fragment) {
        if (fragment == null || StringUtils.isNotBlank(fields.get("title"))) {
            return;
        }
        Session session = fragment.getResourceResolver().adaptTo(Session.class);
        if (session == null) {
            return;
        }
        String propPath = fragment.getPath() + "/jcr:content/data/master/title";
        try {
            if (session.propertyExists(propPath)) {
                fields.put("title", ExtractorSupport.plainText(session.getProperty(propPath).getString()));
            }
        } catch (RepositoryException ignored) {
            LOG.error("Operation failed", ignored);
            // leave title unset
        }
    }

    /**
     * Core Components multi CF stores a flattened preview in {@code text} starting with the title.
     * shortcut: only used when title element is invisible via ValueMap alias; drop when CF API title is reliable.
     */
    private static void enrichTitleFromComponentText(Map<String, String> fields, ValueMap componentProps) {
        if (StringUtils.isNotBlank(fields.get("title"))) {
            return;
        }
        String text = ExtractorSupport.plainText(componentProps.get("text", ""));
        if (StringUtils.isBlank(text)) {
            return;
        }
        // "Overnight Colorado Rock Climbing Activity Rock Climbing Adventure Type ..."
        for (String marker : List.of(" Activity ", " Adventure Type ", " Trip Length ")) {
            int idx = text.indexOf(marker);
            if (idx > 0) {
                fields.put("title", text.substring(0, idx).trim());
                return;
            }
        }
    }

    private static String elementContent(ContentElement el) {
        FragmentData data = el.getValue();
        if (data != null && data.getValue() != null) {
            Object v = data.getValue();
            if (v instanceof String || v instanceof Number) {
                return String.valueOf(v);
            }
        }
        return StringUtils.defaultString(el.getContent());
    }

    private static String plainObject(Object value) {
        if (value instanceof Number) {
            return String.valueOf(value);
        }
        if (value instanceof String) {
            return ExtractorSupport.richTextToMarkdown((String) value);
        }
        return "";
    }

    private static List<String> elementNames(ValueMap componentProps) {
        List<String> out = new ArrayList<>();
        Object raw = componentProps.get("elementNames");
        if (raw instanceof String[]) {
            for (String n : (String[]) raw) {
                if (StringUtils.isNotBlank(n)) {
                    out.add(n.trim());
                }
            }
        } else if (raw instanceof String && StringUtils.isNotBlank((String) raw)) {
            out.add(((String) raw).trim());
        }
        return out;
    }

    private static List<String> resolveKeys(Map<String, String> fields) {
        LinkedHashSet<String> keys = new LinkedHashSet<>(DEFAULT_KEYS);
        keys.addAll(fields.keySet());
        return new ArrayList<>(keys);
    }
}
