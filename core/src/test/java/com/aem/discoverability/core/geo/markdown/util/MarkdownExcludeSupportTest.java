package com.aem.discoverability.core.geo.markdown.util;

import java.util.List;
import java.util.Set;

import org.apache.sling.api.resource.Resource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import com.aem.discoverability.core.testcontext.AppAemContext;

import io.wcm.testing.mock.aem.junit5.AemContext;
import io.wcm.testing.mock.aem.junit5.AemContextExtension;

@ExtendWith(AemContextExtension.class)
class MarkdownExcludeSupportTest {

    private final AemContext context = AppAemContext.newAemContext();

    @Test
    void matchesNodeNameAndComponentsAlias() {
        Resource text = context.create().resource("/content/site/jcr:content/root/promo",
                "sling:resourceType", "wknd/components/text");
        Assertions.assertTrue(MarkdownExcludeSupport.isExcluded(text, List.of("promo")));
        Assertions.assertTrue(MarkdownExcludeSupport.isExcluded(text, List.of("components/text")));
        Assertions.assertFalse(MarkdownExcludeSupport.isExcluded(text, List.of("teaser")));
        Assertions.assertFalse(MarkdownExcludeSupport.isExcluded(text, Set.of()));
    }

    @Test
    void matchesRelativePathUnderContent() {
        Resource teaser = context.create().resource("/content/site/jcr:content/root/container/teaser",
                "sling:resourceType", "wknd/components/teaser");
        Assertions.assertTrue(MarkdownExcludeSupport.isExcluded(teaser, List.of("root/container/teaser")));
        Assertions.assertFalse(MarkdownExcludeSupport.isExcluded(teaser, List.of("root/other/teaser")));
    }
}
