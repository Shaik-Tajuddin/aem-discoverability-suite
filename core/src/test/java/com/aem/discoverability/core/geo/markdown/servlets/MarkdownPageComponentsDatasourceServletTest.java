package com.aem.discoverability.core.geo.markdown.servlets;

import java.util.List;
import java.util.stream.Collectors;

import org.apache.sling.api.resource.Resource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import com.aem.discoverability.core.geo.markdown.util.ExcludableComponent;
import com.aem.discoverability.core.geo.markdown.util.MarkdownExcludableComponentCollector;
import com.aem.discoverability.core.testcontext.AppAemContext;

import io.wcm.testing.mock.aem.junit5.AemContext;
import io.wcm.testing.mock.aem.junit5.AemContextExtension;

@ExtendWith(AemContextExtension.class)
class MarkdownPageComponentsDatasourceServletTest {

    private final AemContext context = AppAemContext.newAemContext();

    @Test
    void treePrefixMatchesNestedStyle() {
        Assertions.assertEquals("", MarkdownPageComponentsDatasourceServlet.treePrefix(0));
        Assertions.assertEquals("\u00A0\u00A0\u2514 ",
                MarkdownPageComponentsDatasourceServlet.treePrefix(1));
    }

    @Test
    void humanizeMatchesContentTreeTypeNames() {
        Assertions.assertEquals("Title",
                MarkdownExcludableComponentCollector.humanizeType("title"));
        Assertions.assertEquals("Text",
                MarkdownExcludableComponentCollector.humanizeType("text"));
        Assertions.assertEquals("Experience Fragment",
                MarkdownExcludableComponentCollector.humanizeType("experiencefragment"));
        Assertions.assertEquals("Container",
                MarkdownExcludableComponentCollector.humanizeType("container"));
    }

    @Test
    void collectorUsesTypeColonPreviewStyle() {
        context.create().page("/content/site/about", "about", "About");
        context.create().resource("/content/site/about/jcr:content/root",
                "sling:resourceType", "wknd/components/container");
        context.create().resource("/content/site/about/jcr:content/root/title",
                "sling:resourceType", "wknd/components/title",
                "jcr:title", "About Us");
        context.create().resource("/content/site/about/jcr:content/root/text",
                "sling:resourceType", "wknd/components/text",
                "text", "<p>Meet the outstanding individuals responsible for bringing you stories.</p>");

        Resource page = context.resourceResolver().getResource("/content/site/about");
        List<ExcludableComponent> items = MarkdownExcludableComponentCollector.collect(page);

        ExcludableComponent title = items.stream()
                .filter(c -> "root/title".equals(c.getRelativePath()))
                .findFirst()
                .orElseThrow();
        Assertions.assertEquals("Title", title.getTypeLabel());
        Assertions.assertEquals("About Us", title.getPreview());
        String label = MarkdownPageComponentsDatasourceServlet.treePrefix(title.getLevel())
                + title.getTypeLabel() + ": " + title.getPreview();
        Assertions.assertEquals("\u00A0\u00A0\u2514 Title: About Us", label);

        ExcludableComponent text = items.stream()
                .filter(c -> "root/text".equals(c.getRelativePath()))
                .findFirst()
                .orElseThrow();
        Assertions.assertEquals("Text", text.getTypeLabel());
        Assertions.assertTrue(text.getPreview().startsWith("Meet the outstanding"));
        Assertions.assertTrue(text.getPreview().length() <= 40);
        Assertions.assertTrue(text.getPreview().endsWith("..."));
    }

    @Test
    void experienceFragmentIsSingleLeafWithContributorName() {
        context.create().page("/content/site/about", "about", "About");
        context.create().resource("/content/site/about/jcr:content/root",
                "sling:resourceType", "wknd/components/container");
        context.create().resource(
                "/content/site/about/jcr:content/root/experiencefragment",
                "sling:resourceType", "wknd/components/experiencefragment",
                "fragmentVariationPath",
                "/content/experience-fragments/wknd/en/contributors/kumar-selveraj/master");
        // Nested noise under XF must not appear in the exclude list.
        context.create().resource(
                "/content/site/about/jcr:content/root/experiencefragment/cq:responsive",
                "jcr:primaryType", "nt:unstructured");
        context.create().resource(
                "/content/site/about/jcr:content/root/experiencefragment/inner",
                "sling:resourceType", "wknd/components/title",
                "jcr:title", "Should Not List");

        Resource page = context.resourceResolver().getResource("/content/site/about");
        List<ExcludableComponent> items = MarkdownExcludableComponentCollector.collect(page);
        List<ExcludableComponent> xfs = items.stream()
                .filter(c -> c.getRelativePath().contains("experiencefragment"))
                .collect(Collectors.toList());
        Assertions.assertEquals(1, xfs.size());
        Assertions.assertEquals("Experience Fragment", xfs.get(0).getTypeLabel());
        Assertions.assertEquals("Kumar Selveraj", xfs.get(0).getPreview());
        Assertions.assertTrue(items.stream().noneMatch(c -> "Should Not List".equals(c.getPreview())));
    }
}
