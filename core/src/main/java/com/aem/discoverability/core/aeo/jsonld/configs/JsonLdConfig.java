package com.aem.discoverability.core.aeo.jsonld.configs;

import org.apache.sling.caconfig.annotation.Configuration;
import org.apache.sling.caconfig.annotation.Property;

/**
 * JSON-LD enablement, Organization/WebSite defaults, and component-tree walk limits.
 */
@Configuration(label = "Discoverability JSON-LD",
        description = "Enablement, Organization/WebSite defaults, and component-tree walk limits.")
public @interface JsonLdConfig {

    @Property(label = "Enabled")
    boolean enabled() default false;

    @Property(label = "Organization name")
    String organizationName() default "";

    @Property(label = "Organization logo URL",
            description = "Absolute http(s) URL; host must match the Externalizer publish origin.")
    String organizationLogoUrl() default "";

    @Property(label = "Website name")
    String websiteName() default "";

    @Property(label = "Include Organization node")
    boolean includeOrganization() default true;

    @Property(label = "Include WebSite node")
    boolean includeWebSite() default true;

    @Property(label = "Auto WebPage")
    boolean autoWebPage() default true;

    @Property(label = "Auto BreadcrumbList")
    boolean autoBreadcrumb() default true;

    @Property(label = "Max component depth", description = "Maximum resource-tree depth walked for JSON-LD components.")
    int maxDepth() default 20;

    @Property(label = "Max components",
            description = "Maximum discoverability/components/jsonld nodes accepted while walking.")
    int maxComponents() default 200;
}
