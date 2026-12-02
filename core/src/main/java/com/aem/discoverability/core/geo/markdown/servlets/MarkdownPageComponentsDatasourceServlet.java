package com.aem.discoverability.core.geo.markdown.servlets;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.servlet.Servlet;

import org.apache.commons.lang3.StringUtils;
import org.apache.sling.api.SlingHttpServletRequest;
import org.apache.sling.api.SlingHttpServletResponse;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ResourceResolver;
import org.apache.sling.api.resource.ResourceUtil;
import org.apache.sling.api.servlets.SlingSafeMethodsServlet;
import org.apache.sling.api.wrappers.ValueMapDecorator;
import org.osgi.service.component.annotations.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.adobe.granite.ui.components.ds.DataSource;
import com.adobe.granite.ui.components.ds.SimpleDataSource;
import com.adobe.granite.ui.components.ds.ValueMapResource;
import com.aem.discoverability.core.geo.markdown.util.ExcludableComponent;
import com.aem.discoverability.core.geo.markdown.util.MarkdownExcludableComponentCollector;
import com.day.cq.wcm.api.Page;
import com.day.cq.wcm.api.PageManager;

/**
 * Granite datasource listing page components as a nested tree for Markdown exclude suggestions.
 * <p>
 * Content-tree style labels: {@code Type: preview} (preview ≤40 chars). Values are relative paths
 * under {@code jcr:content}.
 */
@Component(service = Servlet.class, property = {
        "sling.servlet.resourceTypes=discoverability/datasources/markdown-page-components",
        "sling.servlet.methods=GET"
})
public class MarkdownPageComponentsDatasourceServlet extends SlingSafeMethodsServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOG = LoggerFactory.getLogger(MarkdownPageComponentsDatasourceServlet.class);
    /** Four NBSPs — Coral select collapses normal spaces. */
    private static final String INDENT = "\u00A0\u00A0\u00A0\u00A0";
    private static final String BRANCH = "\u00A0\u00A0\u2514 ";

    @Override
    protected void doGet(SlingHttpServletRequest request, SlingHttpServletResponse response) throws IOException {
        try {
            String itemPath = request.getParameter("item");
            if (StringUtils.isBlank(itemPath) && request.getRequestPathInfo() != null) {
                itemPath = request.getRequestPathInfo().getSuffix();
            }
            request.setAttribute(DataSource.class.getName(), buildDataSource(itemPath, request));
        } catch (Exception e) {
            LOG.error("Operation failed", e);
            LOG.debug("Failed to build markdown exclude datasource: {}", e.getMessage());
            List<Resource> empty = new ArrayList<>();
            request.setAttribute(DataSource.class.getName(), new SimpleDataSource(empty.iterator()));
        }
    }

    private SimpleDataSource buildDataSource(String itemPath, SlingHttpServletRequest request) {
        List<Resource> empty = new ArrayList<>();
        if (StringUtils.isBlank(itemPath)) {
            return new SimpleDataSource(empty.iterator());
        }

        String normalizedPath = ResourceUtil.normalize(itemPath);
        if (normalizedPath == null || !normalizedPath.startsWith("/content/")) {
            LOG.debug("Invalid item path for datasource: {}", itemPath);
            return new SimpleDataSource(empty.iterator());
        }

        ResourceResolver resolver = request.getResourceResolver();
        Resource pageResource = resolvePageResource(resolver, normalizedPath);
        if (pageResource == null) {
            LOG.debug("Page resource not found: {}", normalizedPath);
            return new SimpleDataSource(empty.iterator());
        }

        List<Resource> items = new ArrayList<>();
        for (ExcludableComponent component : MarkdownExcludableComponentCollector.collect(pageResource)) {
            Map<String, Object> props = new LinkedHashMap<>();
            // Content tree style: "Title: About Us", "Text: Meet the outstanding…"
            props.put("text", treePrefix(component.getLevel())
                    + component.getTypeLabel()
                    + ": "
                    + component.getPreview());
            props.put("value", component.getRelativePath());
            items.add(new ValueMapResource(resolver, "", "nt:unstructured", new ValueMapDecorator(props)));
        }
        return new SimpleDataSource(items.iterator());
    }

    private static Resource resolvePageResource(ResourceResolver resolver, String normalizedPath) {
        Resource resource = resolver.getResource(normalizedPath);
        if (resource == null) {
            return null;
        }
        PageManager pageManager = resolver.adaptTo(PageManager.class);
        if (pageManager != null) {
            Page page = pageManager.getContainingPage(resource);
            if (page != null) {
                Resource pageRes = resolver.getResource(page.getPath());
                return pageRes != null ? pageRes : resource;
            }
        }
        return resource;
    }

    /** Non-breaking spaces survive HTML whitespace collapsing, so nesting stays visible in the dropdown. */
    static String treePrefix(int level) {
        return level == 0 ? "" : INDENT.repeat(level - 1) + BRANCH;
    }
}
