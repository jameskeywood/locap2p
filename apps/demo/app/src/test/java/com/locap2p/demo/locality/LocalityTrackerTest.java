package com.locap2p.demo.locality;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.locap2p.demo.model.locality.LocalityEvent;
import com.locap2p.demo.model.player.Player;
import com.locap2p.demo.model.player.Position;

class LocalityTrackerTest {
    private static final long OBSERVED_AT_NANOS = 1_000L;
    private static final Position ORIGIN = new Position(0, 0);

    @Test
    void hasNoScoreForUnknownPeerPlayer() {
        LocalityTracker tracker = new LocalityTracker();

        assertTrue(tracker.score("peer").isEmpty());
        assertTrue(tracker.snapshot().isEmpty());
    }

    @Test
    void peerPlayerMovedStoresOnlyThatPeerPlayersScore() {
        LocalityTracker tracker = new LocalityTracker();
        Player first = player("first", new Position(2, 0));
        Player second = player("second", new Position(4, 0));

        tracker.peerPlayerMoved(ORIGIN, first);
        tracker.peerPlayerMoved(ORIGIN, second);

        assertEquals(
                LocalityScore.between(ORIGIN, first.position()),
                tracker.score("first").orElseThrow());
        assertEquals(
                LocalityScore.between(ORIGIN, second.position()),
                tracker.score("second").orElseThrow());
    }

    @Test
    void peerPlayerMovedReturnsChangedScore() {
        LocalityTracker tracker = new LocalityTracker();
        Player peerPlayer = player("peer", new Position(2, 0));

        List<LocalityEvent> updates = tracker.peerPlayerMoved(ORIGIN, peerPlayer);

        assertEquals(1, updates.size());
        assertEquals("peer", updates.get(0).peerId());
        assertEquals(
                LocalityScore.between(ORIGIN, peerPlayer.position()),
                updates.get(0).score());
    }

    @Test
    void localPlayerMovedReturnsChangedScores() {
        LocalityTracker tracker = new LocalityTracker();
        Player first = player("first", new Position(2, 0));
        Player second = player("second", new Position(4, 0));
        tracker.peerPlayerMoved(ORIGIN, first);
        tracker.peerPlayerMoved(ORIGIN, second);

        List<LocalityEvent> updates = tracker.localPlayerMoved(
                new Position(1, 0),
                List.of(first, second));

        assertEquals(2, updates.size());
        assertEquals(
                LocalityScore.between(new Position(1, 0), first.position()),
                updates.get(0).score());
        assertEquals(
                LocalityScore.between(new Position(1, 0), second.position()),
                updates.get(1).score());
    }

    @Test
    void localPlayerMovedRecalculatesEveryPeerPlayer() {
        LocalityTracker tracker = new LocalityTracker();
        Player first = player("first", new Position(2, 0));
        Player second = player("second", new Position(4, 0));
        tracker.peerPlayerMoved(ORIGIN, first);
        tracker.peerPlayerMoved(ORIGIN, second);

        Position newLocal = new Position(1, 0);
        tracker.localPlayerMoved(newLocal, List.of(first, second));

        assertEquals(
                LocalityScore.between(newLocal, first.position()),
                tracker.score("first").orElseThrow());
        assertEquals(
                LocalityScore.between(newLocal, second.position()),
                tracker.score("second").orElseThrow());
    }

    @Test
    void peerPlayerLeftRemovesScore() {
        LocalityTracker tracker = new LocalityTracker();
        Player peerPlayer = player("peer", new Position(2, 0));
        tracker.peerPlayerMoved(ORIGIN, peerPlayer);

        tracker.peerPlayerLeft("peer");

        assertTrue(tracker.score("peer").isEmpty());
        assertTrue(tracker.snapshot().isEmpty());
    }

    private static Player player(String nodeId, Position position) {
        return new Player(nodeId, position, 1, OBSERVED_AT_NANOS);
    }
}
