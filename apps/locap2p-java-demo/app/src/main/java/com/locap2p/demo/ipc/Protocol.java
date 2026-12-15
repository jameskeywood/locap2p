package com.locap2p.demo.ipc;

import java.io.IOException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import com.locap2p.demo.json.Json;
import com.locap2p.demo.model.ipc.ApplicationFrame;
import com.locap2p.demo.model.ipc.FrameworkEvent;
import com.locap2p.demo.model.ipc.FrameworkFrame;
import com.locap2p.demo.model.player.Position;
import com.locap2p.demo.model.player.PositionEvent;

/**
 * Encodes and decodes IPC frames exchanged with the framework host.
 */
public final class Protocol {
    private static final ObjectMapper MAPPER = Json.mapper();

    private Protocol() {
    }

    public static FrameworkFrame parseFrameworkFrame(String line) throws IOException {
        JsonNode root = MAPPER.readTree(line);
        String type = root.path("type").asText();

        return switch (type) {
            case "ready" -> new FrameworkFrame.Ready(root.path("node_id").asText());

            case "event" -> new FrameworkFrame.Event(
                    MAPPER.treeToValue(root.path("event"), FrameworkEvent.class));

            case "peer_joined" -> new FrameworkFrame.PeerJoined(root.path("node_id").asText());

            case "peer_left" -> new FrameworkFrame.PeerLeft(root.path("node_id").asText());

            case "error" -> new FrameworkFrame.Error(root.path("message").asText());

            default -> throw new IllegalArgumentException("unknown frame type: " + type);
        };
    }

    public static String encode(ApplicationFrame frame) {
        ObjectNode root = switch (frame) {
            case ApplicationFrame.Configure configure -> {
                ObjectNode node = MAPPER.createObjectNode();
                node.put("type", "configure");
                node.set("config", MAPPER.valueToTree(configure.config()));
                yield node;
            }
            case ApplicationFrame.Publish publish -> {
                ObjectNode node = MAPPER.createObjectNode();
                node.put("type", "publish");
                node.set("payload", MAPPER.valueToTree(publish.payload()));
                yield node;
            }
            case ApplicationFrame.Locality locality -> {
                ObjectNode node = MAPPER.createObjectNode();
                node.put("type", "locality");
                node.put("node_id", locality.nodeId());
                node.put("score", locality.score());
                yield node;
            }
            case ApplicationFrame.Trust trust -> {
                ObjectNode node = MAPPER.createObjectNode();
                node.put("type", "trust");
                node.put("node_id", trust.nodeId());
                node.put("score", trust.score());
                yield node;
            }
        };

        return root.toString();
    }

    public static PositionEvent parsePositionEvent(FrameworkEvent event) throws IOException {
        Position position = MAPPER.treeToValue(event.payload(), Position.class);

        return new PositionEvent(event.author(), position, event.seq());
    }
}
