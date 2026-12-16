package com.locap2p.demo.ipc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;

import com.locap2p.demo.json.Json;
import com.locap2p.demo.model.config.FrameworkConfig;
import com.locap2p.demo.model.ipc.ApplicationFrame;
import com.locap2p.demo.model.ipc.FrameworkFrame;
import com.locap2p.demo.model.player.Position;
import com.locap2p.demo.model.player.PositionEvent;

class ProtocolTest {
    private static final ObjectMapper MAPPER = Json.mapper();

    @Test
    void testParsesEventFrame() throws IOException {
        String line = """
                {
                  "type": "event",
                  "event": {
                    "id": "e1",
                    "author": "peer",
                    "seq": 2,
                    "timestamp_nanos": 10,
                    "payload": {"x": 3, "y": 4}
                  }
                }
                """;

        FrameworkFrame message = Protocol.parseFrameworkFrame(line);

        FrameworkFrame.Event event = assertInstanceOf(FrameworkFrame.Event.class, message);

        assertEquals("peer", event.event().author());
        assertEquals(2, event.event().seq());
        assertEquals(10, event.event().timestampNanos());
        assertEquals(
                new PositionEvent("peer", new Position(3, 4), 2),
                Protocol.parsePositionEvent(event.event()));
    }

    @Test
    void testParsesPeerFrames() throws IOException {
        FrameworkFrame joined = Protocol.parseFrameworkFrame(
                "{\"type\":\"peer_joined\",\"node_id\":\"peer\"}");
        FrameworkFrame left = Protocol.parseFrameworkFrame(
                "{\"type\":\"peer_left\",\"node_id\":\"peer\"}");

        assertEquals(new FrameworkFrame.PeerJoined("peer"), joined);
        assertEquals(new FrameworkFrame.PeerLeft("peer"), left);
    }

    @Test
    void testRejectsUnknownFrameType() {
        assertThrows(
                IllegalArgumentException.class,
                () -> Protocol.parseFrameworkFrame("{\"type\":\"unknown\"}"));
    }

    @Test
    void testSerializesPublishFrame() throws IOException {
        JsonNode frame = MAPPER.readTree(
                Protocol.encode(new ApplicationFrame.Publish(new Position(1, 2))));

        assertEquals("publish", frame.path("type").asText());
        assertEquals(1, frame.path("payload").path("x").asInt());
        assertEquals(2, frame.path("payload").path("y").asInt());
    }

    @Test
    void testSerializesLocalityFrame() throws IOException {
        JsonNode frame = MAPPER.readTree(
                Protocol.encode(new ApplicationFrame.Locality("peer", 0.82)));

        assertEquals("locality", frame.path("type").asText());
        assertEquals("peer", frame.path("node_id").asText());
        assertEquals(0.82, frame.path("score").asDouble(), 0.0);
    }

    @Test
    void testSerializesTrustFrame() throws IOException {
        JsonNode frame = MAPPER.readTree(
                Protocol.encode(new ApplicationFrame.Trust("peer", -0.4)));

        assertEquals("trust", frame.path("type").asText());
        assertEquals("peer", frame.path("node_id").asText());
        assertEquals(-0.4, frame.path("score").asDouble(), 0.0);
    }

    @Test
    void testSerializesConfigureFrameWithSnakeCaseFields() throws IOException {
        JsonNode frame = MAPPER.readTree(
                Protocol.encode(new ApplicationFrame.Configure(config())));

        assertEquals("configure", frame.path("type").asText());

        JsonNode config = frame.path("config");
        assertEquals(1, config.path("schema_version").asInt());
        assertEquals("demo", config.path("application").path("session").asText());
        assertEquals(
                "/ip4/0.0.0.0/tcp/0",
                config.path("network").path("listen_addrs").path(0).asText());
        assertEquals(
                1000,
                config.path("network").path("request_timeout_ms").asInt());
        assertEquals(
                true,
                config.path("network").path("enable_mdns").asBoolean());
        assertEquals(
                true,
                config.path("gossip").path("event_lifetime_ms").isNull());
    }

    private static FrameworkConfig config() {
        return new FrameworkConfig(
                1,
                new FrameworkConfig.Application("locap2p-demo/1", "demo"),
                new FrameworkConfig.Identity("state/demo/node.key"),
                new FrameworkConfig.Network(
                        List.of("/ip4/0.0.0.0/tcp/0"),
                        1000,
                        true),
                new FrameworkConfig.Discovery(List.of()),
                new FrameworkConfig.Connectivity(
                        List.of(),
                        false,
                        true,
                        false),
                new FrameworkConfig.Gossip(
                        1000,
                        3,
                        64,
                        10000,
                        1000,
                        null));
    }
}
