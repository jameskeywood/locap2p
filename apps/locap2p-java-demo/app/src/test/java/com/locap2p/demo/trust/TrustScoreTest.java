package com.locap2p.demo.trust;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.locap2p.demo.model.player.Player;
import com.locap2p.demo.model.player.Position;

class TrustScoreTest {
    @Test
    void everyPeerStartsNeutral() {
        Player localPlayer = new Player("local", new Position(0, 0), 1, 0);
        Player peerPlayer = new Player("peer", new Position(3, 4), 1, 0);

        assertEquals(TrustScore.NEUTRAL, TrustScore.between(localPlayer, peerPlayer));
    }
}
