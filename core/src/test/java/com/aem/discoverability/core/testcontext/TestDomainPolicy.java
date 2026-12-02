package com.aem.discoverability.core.testcontext;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;

import com.aem.discoverability.core.seo.robots.services.impl.DomainPolicyImpl;
import com.day.cq.commons.Externalizer;

/**
 * Test helpers: a simple {@link Externalizer} stub and a {@link DomainPolicyImpl} wired to it.
 */
public final class TestDomainPolicy {

    public static final String ORIGIN = "https://www.example.com";

    private TestDomainPolicy() {
    }

    /** Externalizer stub: {@code publishLink(resolver, path)} returns {@link #ORIGIN} + path. */
    public static Externalizer externalizer() {
        Externalizer externalizer = mock(Externalizer.class);
        when(externalizer.publishLink(any(), anyString()))
                .thenAnswer(invocation -> ORIGIN + invocation.getArgument(1, String.class));
        return externalizer;
    }

    /** Domain policy backed by {@link #externalizer()}. */
    public static DomainPolicyImpl create() {
        return create(externalizer());
    }

    /** Domain policy backed by the given Externalizer ({@code null} = no Externalizer available). */
    public static DomainPolicyImpl create(Externalizer externalizer) {
        DomainPolicyImpl policy = new DomainPolicyImpl();
        try {
            Field field = DomainPolicyImpl.class.getDeclaredField("externalizer");
            field.setAccessible(true);
            field.set(policy, externalizer);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
        return policy;
    }
}
