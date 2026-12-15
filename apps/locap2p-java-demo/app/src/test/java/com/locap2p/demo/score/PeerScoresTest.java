package com.locap2p.demo.score;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import com.locap2p.demo.model.player.Player;
import com.locap2p.demo.model.player.Position;

class PeerScoresTest {
    private static final Player LOCAL_PLAYER =
            new Player("local", new Position(0, 0), 1, 0);
    private static final Player PREVIOUS_PEER_PLAYER =
            new Player("peer", new Position(0, 0), 1, 0);
    private static final Player PEER_PLAYER =
            new Player("peer", new Position(1, 0), 2, 0);

    @Test
    void testLocalPlayerMoveEvaluatesOnlyLocality() {
        AtomicInteger localityCalls = new AtomicInteger();
        AtomicInteger trustCalls = new AtomicInteger();
        PeerScores scores = scores(localityCalls, trustCalls);

        scores.onLocalPlayerMoved(LOCAL_PLAYER, List.of(PEER_PLAYER));

        assertEquals(1, localityCalls.get());
        assertEquals(0, trustCalls.get());
    }

    @Test
    void testPeerPlayerMoveEvaluatesEveryMetric() {
        AtomicInteger localityCalls = new AtomicInteger();
        AtomicInteger trustCalls = new AtomicInteger();
        PeerScores scores = scores(localityCalls, trustCalls);

        scores.onPeerPlayerMoved(LOCAL_PLAYER, PREVIOUS_PEER_PLAYER, PEER_PLAYER);

        assertEquals(1, localityCalls.get());
        assertEquals(1, trustCalls.get());
    }

    @Test
    void testPeerPlayerLeftClearsEveryMetric() {
        PeerScores scores = scores(new AtomicInteger(), new AtomicInteger());
        scores.onPeerPlayerMoved(LOCAL_PLAYER, PREVIOUS_PEER_PLAYER, PEER_PLAYER);

        scores.peerPlayerLeft("peer");

        assertTrue(scores.score(PeerMetric.LOCALITY, "peer").isEmpty());
        assertTrue(scores.score(PeerMetric.TRUST, "peer").isEmpty());
    }

    private static PeerScores scores(
            AtomicInteger localityCalls,
            AtomicInteger trustCalls) {

        return new PeerScores(
                new PeerScoreTracker(PeerMetric.LOCALITY, (local, peer) -> {
                    localityCalls.incrementAndGet();
                    return 0.5;
                }),
                new PeerScoreTracker(PeerMetric.TRUST, (local, peer) -> {
                    trustCalls.incrementAndGet();
                    return 0.0;
                }));
    }
}
