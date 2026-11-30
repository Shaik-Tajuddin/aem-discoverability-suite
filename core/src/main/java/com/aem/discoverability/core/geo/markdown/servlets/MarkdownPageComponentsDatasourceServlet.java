package com.aem.discoverability.core.geo.markdown.servlets;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.servlet.Servlet;
import javax.servlet.ServletException;

import org.apache.commons.lang3.StringUtils;
import org.apache.sling.api.SlingHttpServletRequest;
import org.apache.sling.api.SlingHttpServletResponse;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ResourceMetadata;
import org.apache.sling.api.resource.ResourceResolver;
import org.apache.sling.api.resource.ValueMap;
import org.apache.sling.api.servlets.SlingSafeMethodsServlet;
import org.apache.sling.api.wrappers.ValueMapDecorator;
import org.osgi.service.component.annotations.Component;

import com.adobe.granite.ui.components.ds.DataSource;
import com.adobe.granite.ui.components.ds.SimpleDataSource;
import com.adobe.granite.ui.components.ds.ValueMapResource;
import com.day.cq.wcm.api.Page;
import com.day.cq.wcm.api.PageManager;

/**
 * Granite datasource listing components under the current page for Markdown exclude suggestions.
 * <p>
 * Values are node names; text is {@code nodeName — label}.
 */
@Component(service = Servlet.class, property = {
        "sling.servlet.resourceTypes=discoverability/datasources/markdown-page-components",
        "sling.servlet.methods=GET"
})
public class MarkdownPageComponentsDatasourceServlet extends SlingSafeMethodsServlet {

    private static final long serialVersionUID = 1L;
    private static final int MAX_ITEMS = 200;

    @Override
    protected void doGet(SlingHttpServletRequest request, SlingHttpServletResponse response)
            throws ServletException, IOException {
        List<Resource> items = new ArrayList<>();
        ResourceResolver resolver = request.getResourceResolver();
        Resource content = resolvePageContent(request, resolver);
        if (content != null) {
            collect(content, items, resolver, 0);
        }
        request.setAttribute(DataSource.class.getName(), new SimpleDataSource(items.iterator()));
    }

    private static Resource resolvePageContent(SlingHttpServletRequest request, ResourceResolver resolver) {
        String path = StringUtils.firstNonBlank(
                request.getParameter("item"),
                request.getRequestPathInfo().getSuffix());
        if (StringUtils.isBlank(path)) {
            return null;
        }
        PageManager pageManager = resolver.adaptTo(PageManager.class);
        if (pageManager != null) {
            Page page = pageManager.getContainingPage(path);
            if (page != null) {
                return page.getContentResource();
            }
        }
        Resource resource = resolver.getResource(path);
        if (resource == null) {
            return null;
        }
        if ("jcr:content".equals(resource.getName())) {
            return resource;
        }
        Resource content = resource.getChild("jcr:content");
        return content != null ? content : resource;
    }

    private static void collect(Resource resource, List<Resource> items, ResourceResolver resolver, int depth) {
        if (items.size() >= MAX_ITEMS || depth > 40) {
            return;
        }
        for (Resource child : resource.getChildren()) {
            if (items.size() >= MAX_ITEMS) {
                return;
            }
            String type = StringUtils.trimToEmpty(child.getResourceType());
            if (StringUtils.isNotBlank(type) && !"cq/Page".equals(type) && !type.startsWith("cq/Page/")) {
                String label = displayLabel(child);
                Map<String, Object> map = new HashMap<>();
                map.put("value", child.getName());
                map.put("text", child.getName() + " — " + label);
                items.add(new ValueMapResource(resolver, new ResourceMetadata(), "nt:unstructured",
                        new ValueMapDecorator(map)));
            }
            collect(child, items, resolver, depth + 1);
        }
    }

    private static String displayLabel(Resource component) {
        ValueMap vm = component.getValueMap();
        String label = StringUtils.firstNonBlank(
                vm.get("jcr:title", ""),
                vm.get("cq:panelTitle", ""),
                plainSnippet(vm.get("text", "")),
                component.getName());
        if (label.length() > 80) {
            return label.substring(0, 77) + "...";
        }
        return label;
    }

    private static String plainSnippet(String htmlOrText) {
        if (StringUtils.isBlank(htmlOrText)) {
            return "";
        }
        return htmlOrText.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
    }
}
