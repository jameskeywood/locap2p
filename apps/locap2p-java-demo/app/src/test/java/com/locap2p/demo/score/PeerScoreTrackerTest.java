package com.locap2p.demo.score;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.locap2p.demo.locality.LocalityScore;
import com.locap2p.demo.model.player.Player;
import com.locap2p.demo.model.player.Position;
import com.locap2p.demo.model.score.PeerScoreUpdate;

class PeerScoreTrackerTest {
    private static final long OBSERVED_AT_NANOS = 1_000L;
    private static final Position ORIGIN = new Position(0, 0);

    @Test
    void testHasNoScoreForUnknownPeerPlayer() {
        PeerScoreTracker tracker = localityTracker();

        assertTrue(tracker.score("peer").isEmpty());
        assertTrue(tracker.snapshot().isEmpty());
    }

    @Test
    void testEvaluateStoresOnlyThatPeerPlayersScore() {
        PeerScoreTracker tracker = localityTracker();
        Player first = player("first", new Position(2, 0));
        Player second = player("second", new Position(4, 0));

        tracker.evaluate(player("local", ORIGIN), first);
        tracker.evaluate(player("local", ORIGIN), second);

        assertEquals(
                LocalityScore.between(ORIGIN, first.position()),
                tracker.score("first").orElseThrow());
        assertEquals(
                LocalityScore.between(ORIGIN, second.position()),
                tracker.score("second").orElseThrow());
    }

    @Test
    void testEvaluateReturnsChangedScore() {
        PeerScoreTracker tracker = localityTracker();
        Player peerPlayer = player("peer", new Position(2, 0));

        List<PeerScoreUpdate> updates = tracker.evaluate(
                player("local", ORIGIN),
                peerPlayer);

        assertEquals(1, updates.size());
        assertEquals(PeerMetric.LOCALITY, updates.get(0).metric());
        assertEquals("peer", updates.get(0).peerId());
        assertEquals(
                LocalityScore.between(ORIGIN, peerPlayer.position()),
                updates.get(0).score());
    }

    @Test
    void testEvaluateAllReturnsChangedScores() {
        PeerScoreTracker tracker = localityTracker();
        Player first = player("first", new Position(2, 0));
        Player second = player("second", new Position(4, 0));

        List<PeerScoreUpdate> updates = tracker.evaluateAll(
                player("local", ORIGIN),
                List.of(first, second));

        assertEquals(2, updates.size());
        assertEquals(
                LocalityScore.between(ORIGIN, first.position()),
                updates.get(0).score());
        assertEquals(
                LocalityScore.between(ORIGIN, second.position()),
                updates.get(1).score());
    }

    @Test
    void testEvaluateAllRecalculatesEveryPeerPlayer() {
        PeerScoreTracker tracker = localityTracker();
        Player first = player("first", new Position(2, 0));
        Player second = player("second", new Position(4, 0));
        Player localPlayer = player("local", ORIGIN);
        tracker.evaluateAll(localPlayer, List.of(first, second));

        Player movedLocalPlayer = player("local", new Position(1, 0));
        tracker.evaluateAll(movedLocalPlayer, List.of(first, second));

        assertEquals(
                LocalityScore.between(movedLocalPlayer.position(), first.position()),
                tracker.score("first").orElseThrow());
        assertEquals(
                LocalityScore.between(movedLocalPlayer.position(), second.position()),
                tracker.score("second").orElseThrow());
    }

    @Test
    void testUnchangedScoreDoesNotEmitUpdate() {
        PeerScoreTracker tracker = localityTracker();
        Player localPlayer = player("local", ORIGIN);
        Player peerPlayer = player("peer", new Position(2, 0));
        tracker.evaluate(localPlayer, peerPlayer);

        assertTrue(tracker.evaluate(localPlayer, peerPlayer).isEmpty());
    }

    @Test
    void testPeerPlayerLeftRemovesScore() {
        PeerScoreTracker tracker = localityTracker();
        Player peerPlayer = player("peer", new Position(2, 0));
        tracker.evaluate(player("local", ORIGIN), peerPlayer);

        tracker.peerPlayerLeft("peer");

        assertTrue(tracker.score("peer").isEmpty());
        assertTrue(tracker.snapshot().isEmpty());
    }

    private static PeerScoreTracker localityTracker() {
        return new PeerScoreTracker(
                PeerMetric.LOCALITY,
                (localPlayer, peerPlayer) -> LocalityScore.between(
                        localPlayer.position(),
                        peerPlayer.position()));
    }

    private static Player player(String nodeId, Position position) {
        return new Player(nodeId, position, 1, OBSERVED_AT_NANOS);
    }
}
