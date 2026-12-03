package com.locap2p.demo.model.config;

import java.util.List;

/**
 * Configuration passed to the framework host over IPC.
 */
public record FrameworkConfig(
        int schemaVersion,
        Application application,
        Identity identity,
        Network network,
        Discovery discovery,
        Connectivity connectivity,
        Gossip gossip) {

    public record Application(String id, String session) {
    }

    public record Identity(String path) {
    }

    public record Network(
            List<String> listenAddrs,
            long requestTimeoutMs,
            boolean enableMdns) {
    }

    public record Discovery(List<String> bootstrap) {
    }

    public record Connectivity(
            List<String> relay,
            boolean reserveRelay,
            boolean preferDirect,
            boolean enableDcutr) {
    }

    public record Gossip(
            long syncIntervalMs,
            int fanout,
            int maxEventsPerResponse,
            long membershipTtlMs,
            long expiryGraceMs,
            Long eventLifetimeMs) {
    }
}
