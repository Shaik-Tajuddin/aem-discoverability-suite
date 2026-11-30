package com.aem.discoverability.core.ops.impl;

import org.osgi.service.component.annotations.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.aem.discoverability.core.ops.api.GenerationDiagnostics;
import com.aem.discoverability.core.ops.api.GenerationEvent;

@Component(service = GenerationDiagnostics.class)
public class GenerationDiagnosticsImpl implements GenerationDiagnostics {

    private static final Logger LOG = LoggerFactory.getLogger(GenerationDiagnosticsImpl.class);

    @Override
    public void emit(GenerationEvent event) {
        LOG.debug("GenerationDiagnosticsImpl enter");
        if (event == null) {
            LOG.error("Generation diagnostics emit skipped: null event");
            return;
        }
        if ("error".equals(event.getStatus())) {
            LOG.error("{}", event.toJson());
        } else {
            LOG.info("{}", event.toJson());
        }
    }
}
