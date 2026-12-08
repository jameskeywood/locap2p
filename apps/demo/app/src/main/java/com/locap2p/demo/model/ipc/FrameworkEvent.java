package com.locap2p.demo.model.ipc;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * An event received from the framework.
 */
public record FrameworkEvent(
        String id,
        String author,
        long seq,
        long timestampNanos,
        JsonNode payload) {
}
