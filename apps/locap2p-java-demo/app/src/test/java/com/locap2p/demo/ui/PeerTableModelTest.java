package com.locap2p.demo.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.locap2p.demo.model.player.Player;
import com.locap2p.demo.model.player.Position;
import com.locap2p.demo.score.PeerMetric;

class PeerTableModelTest {
    @Test
    void testShowsLocalityAndTrustForEachPeerPlayer() {
        PeerTableModel model = new PeerTableModel();
        Player localPlayer = new Player("local", new Position(0, 0), 0, 0);
        Player peerPlayer = new Player("peer", new Position(3, 4), 1, 0);

        model.setPlayers(
                localPlayer,
                List.of(peerPlayer),
                Map.of(
                        PeerMetric.LOCALITY, Map.of("peer", 0.75),
                        PeerMetric.TRUST, Map.of("peer", -0.25)));

        assertEquals(8, model.getColumnCount());
        assertEquals("Locality", model.getColumnName(5));
        assertEquals("Trust", model.getColumnName(6));
        assertEquals("0.75", model.getValueAt(0, 5));
        assertEquals("-0.25", model.getValueAt(0, 6));
    }

    @Test
    void testShowsMissingScoreAsDash() {
        PeerTableModel model = new PeerTableModel();
        Player localPlayer = new Player("local", new Position(0, 0), 0, 0);
        Player peerPlayer = new Player("peer", new Position(3, 4), 1, 0);

        model.setPlayers(localPlayer, List.of(peerPlayer), Map.of());

        assertEquals("-", model.getValueAt(0, 5));
        assertEquals("-", model.getValueAt(0, 6));
    }
}
