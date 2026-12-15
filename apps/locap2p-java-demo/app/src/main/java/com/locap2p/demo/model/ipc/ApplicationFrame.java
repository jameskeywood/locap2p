package com.locap2p.demo.model.ipc;

import com.locap2p.demo.model.config.FrameworkConfig;

/**
 * A frame sent from the application to the framework host.
 */
public sealed interface ApplicationFrame {
    record Configure(FrameworkConfig config) implements ApplicationFrame {
    }

    record Publish(Object payload) implements ApplicationFrame {
    }

    record Locality(String nodeId, double score) implements ApplicationFrame {
    }

    record Trust(String nodeId, double score) implements ApplicationFrame {
    }
}
