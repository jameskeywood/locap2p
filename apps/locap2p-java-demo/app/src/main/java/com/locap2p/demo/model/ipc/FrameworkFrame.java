package com.locap2p.demo.model.ipc;

/**
 * A frame received from the framework host.
 */
public sealed interface FrameworkFrame {
    record Ready(String nodeId) implements FrameworkFrame {
    }

    record Event(FrameworkEvent event) implements FrameworkFrame {
    }

    record PeerJoined(String nodeId) implements FrameworkFrame {
    }

    record PeerLeft(String nodeId) implements FrameworkFrame {
    }

    record Error(String message) implements FrameworkFrame {
    }
}
