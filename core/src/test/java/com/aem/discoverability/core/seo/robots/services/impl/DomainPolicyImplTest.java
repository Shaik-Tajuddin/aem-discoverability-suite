package com.aem.discoverability.core.seo.robots.services.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.apache.sling.api.resource.ResourceResolver;
import org.junit.jupiter.api.Test;

import com.aem.discoverability.core.seo.sitemap.api.ResolvedConfiguration;
import com.aem.discoverability.core.testcontext.TestDomainPolicy;
import com.day.cq.commons.Externalizer;

class DomainPolicyImplTest {

    private final ResourceResolver resolver = mock(ResourceResolver.class);
    private final ResolvedConfiguration config = ResolvedConfiguration.builder()
            .projectRoot("/content/site")
            .build();

    @Test
    void publicOriginFromExternalizerPublishLink() {
        DomainPolicyImpl policy = TestDomainPolicy.create();

        assertEquals("https://www.example.com", policy.publicOrigin(resolver, config).orElse(null));
    }

    @Test
    void usesProjectRootAndNormalizesOrigin() {
        Externalizer externalizer = mock(Externalizer.class);
        when(externalizer.publishLink(any(), anyString())).thenReturn("HTTPS://WWW.Example.com:8443/content/site");
        DomainPolicyImpl policy = TestDomainPolicy.create(externalizer);

        assertEquals("https://www.example.com:8443", policy.publicOrigin(resolver, config).orElse(null));
        verify(externalizer).publishLink(resolver, "/content/site");
    }

    @Test
    void emptyWithoutExternalizer() {
        assertFalse(TestDomainPolicy.create(null).publicOrigin(resolver, config).isPresent());
    }

    @Test
    void emptyWhenExternalizerReturnsUnusableLink() {
        Externalizer externalizer = mock(Externalizer.class);
        DomainPolicyImpl policy = TestDomainPolicy.create(externalizer);

        when(externalizer.publishLink(any(), anyString())).thenReturn(null);
        assertFalse(policy.publicOrigin(resolver, config).isPresent());
        when(externalizer.publishLink(any(), anyString())).thenReturn("/content/site");
        assertFalse(policy.publicOrigin(resolver, config).isPresent());
        when(externalizer.publishLink(any(), anyString())).thenReturn("ftp://files.example.com/x");
        assertFalse(policy.publicOrigin(resolver, config).isPresent());
        when(externalizer.publishLink(any(), anyString())).thenThrow(new IllegalStateException("boom"));
        assertFalse(policy.publicOrigin(resolver, config).isPresent());
    }

    @Test
    void emptyWithoutResolverConfigurationOrProjectRoot() {
        DomainPolicyImpl policy = TestDomainPolicy.create();

        assertFalse(policy.publicOrigin(null, config).isPresent());
        assertFalse(policy.publicOrigin(resolver, null).isPresent());
        assertFalse(policy.publicOrigin(resolver, ResolvedConfiguration.builder().build()).isPresent());
    }
}
