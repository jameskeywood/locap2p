package com.locap2p.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.locap2p.demo.locality.LocalityScore;
import com.locap2p.demo.model.player.Player;
import com.locap2p.demo.model.player.Position;
import com.locap2p.demo.model.player.PositionEvent;
import com.locap2p.demo.model.score.PeerScoreUpdate;
import com.locap2p.demo.score.PeerMetric;

class ApplicationStateTest {
    private static final String LOCAL_NODE = "local";

    @Test
    void testStartsWithLocalPlayer() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));

        Player localPlayer = state.localPlayer();

        assertEquals(LOCAL_NODE, localPlayer.nodeId());
        assertEquals(new Position(0, 0), localPlayer.position());
        assertEquals(0, localPlayer.seq());
    }

    @Test
    void testAppliesNewerLocalEvents() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));

        assertTrue(state.apply(
                new PositionEvent(LOCAL_NODE, new Position(1, 1), 1)));
        assertFalse(state.apply(
                new PositionEvent(LOCAL_NODE, new Position(0, 0), 0)));
        assertEquals(new Position(1, 1), state.localPlayer().position());
    }

    @Test
    void testTracksRemotePlayersIndependently() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));

        assertTrue(state.apply(
                new PositionEvent("peer", new Position(2, 0), 2)));
        assertFalse(state.apply(
                new PositionEvent("peer", new Position(1, 0), 1)));
        assertEquals(
                new Position(2, 0),
                state.peerPlayer("peer").orElseThrow().position());
        assertEquals(new Position(0, 0), state.localPlayer().position());
    }

    @Test
    void testPeerPlayersExposeTheirOwnState() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));
        state.apply(new PositionEvent("peer", new Position(3, 4), 7));

        List<Player> peerPlayers = state.peerPlayers();

        assertEquals(1, peerPlayers.size());

        Player peerPlayer = peerPlayers.get(0);
        assertEquals("peer", peerPlayer.nodeId());
        assertEquals(new Position(3, 4), peerPlayer.position());
        assertEquals(7, peerPlayer.seq());
        assertTrue(peerPlayer.ageMillis(System.nanoTime()) >= 0);
    }

    @Test
    void testPeerPlayersAreOrderedByNodeId() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));
        state.apply(new PositionEvent("peer-b", new Position(0, 0), 1));
        state.apply(new PositionEvent("peer-a", new Position(0, 0), 1));

        assertEquals(
                List.of("peer-a", "peer-b"),
                state.peerPlayers().stream().map(Player::nodeId).toList());
    }

    @Test
    void testJoinedPeerPlayerWithoutPositionIsOnlyAMember() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));
        state.peerPlayerJoined("peer");

        assertTrue(state.peerPlayers().isEmpty());
        assertTrue(state.peerPlayer("peer").isEmpty());
        assertEquals(1, state.memberCount());
    }

    @Test
    void testLeavingPeerPlayerIsRemovedFromState() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));
        state.peerPlayerJoined("peer");
        state.apply(new PositionEvent("peer", new Position(1, 1), 1));

        assertEquals(1, state.peerPlayers().size());

        state.peerPlayerLeft("peer");

        assertTrue(state.peerPlayers().isEmpty());
        assertTrue(state.peerPlayer("peer").isEmpty());
        assertEquals(0, state.memberCount());
    }

    @Test
    void testTracksScoresForKnownPeerPlayersOnly() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));
        state.peerPlayerJoined("unknown");
        state.apply(new PositionEvent("peer", new Position(2, 0), 1));

        assertTrue(state.score(PeerMetric.LOCALITY, "unknown").isEmpty());
        assertTrue(state.score(PeerMetric.TRUST, "unknown").isEmpty());
        assertTrue(state.score(PeerMetric.LOCALITY, "peer").isPresent());
        assertTrue(state.score(PeerMetric.TRUST, "peer").isPresent());
        assertEquals(
                LocalityScore.between(new Position(0, 0), new Position(2, 0)),
                state.score(PeerMetric.LOCALITY, "peer").orElseThrow());
        assertEquals(
                0.0,
                state.score(PeerMetric.TRUST, "peer").orElseThrow());
    }

    @Test
    void testLocalPlayerMoveRecalculatesPeerLocalityOnly() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));
        state.apply(new PositionEvent("peer", new Position(2, 0), 1));
        state.drainScoreUpdates();

        state.apply(new PositionEvent(LOCAL_NODE, new Position(1, 0), 1));

        assertEquals(
                LocalityScore.between(new Position(1, 0), new Position(2, 0)),
                state.score(PeerMetric.LOCALITY, "peer").orElseThrow());
        assertEquals(
                0.0,
                state.score(PeerMetric.TRUST, "peer").orElseThrow());

        List<PeerScoreUpdate> updates = state.drainScoreUpdates();
        assertEquals(1, updates.size());
        assertEquals(PeerMetric.LOCALITY, updates.get(0).metric());
        assertEquals("peer", updates.get(0).peerId());
    }

    @Test
    void testPeerMoveUpdatesLocalityAndTrust() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));

        state.apply(new PositionEvent("peer", new Position(2, 0), 1));

        List<PeerScoreUpdate> updates = state.drainScoreUpdates();
        assertEquals(2, updates.size());
        assertEquals(
                Set.of(PeerMetric.LOCALITY, PeerMetric.TRUST),
                metrics(updates));
    }

    @Test
    void testPeerMoveRewardsValidMovement() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));
        state.apply(new PositionEvent("peer", new Position(0, 0), 1));

        state.apply(new PositionEvent("peer", new Position(1, 0), 2));

        assertEquals(
                1.0 / 3.0,
                state.score(PeerMetric.TRUST, "peer").orElseThrow(),
                1e-9);
    }

    @Test
    void testPeerMovePenalisesImpossibleMovement() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));
        state.apply(new PositionEvent("peer", new Position(0, 0), 1));

        state.apply(new PositionEvent("peer", new Position(2, 0), 2));

        assertEquals(
                -1.0 / 3.0,
                state.score(PeerMetric.TRUST, "peer").orElseThrow(),
                1e-9);
    }

    @Test
    void testSequenceGapDoesNotPenaliseTrust() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));
        state.apply(new PositionEvent("peer", new Position(0, 0), 1));

        state.apply(new PositionEvent("peer", new Position(2, 0), 5));

        assertEquals(
                0.0,
                state.score(PeerMetric.TRUST, "peer").orElseThrow(),
                1e-9);
    }

    @Test
    void testScoreSnapshotGroupsScoresByMetric() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));
        state.apply(new PositionEvent("peer", new Position(2, 0), 1));

        Map<PeerMetric, Map<String, Double>> snapshot = state.scoreSnapshot();

        assertTrue(snapshot.get(PeerMetric.LOCALITY).containsKey("peer"));
        assertEquals(0.0, snapshot.get(PeerMetric.TRUST).get("peer"));
    }

    @Test
    void testLeavingPeerPlayerRemovesScores() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));
        state.apply(new PositionEvent("peer", new Position(2, 0), 1));

        state.peerPlayerLeft("peer");

        assertTrue(state.score(PeerMetric.LOCALITY, "peer").isEmpty());
        assertTrue(state.score(PeerMetric.TRUST, "peer").isEmpty());
    }

    @Test
    void testPeerMoveQueuesScoreUpdateOnce() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));
        state.apply(new PositionEvent("peer", new Position(2, 0), 1));
        state.drainScoreUpdates();

        state.apply(new PositionEvent("peer", new Position(2, 0), 2));

        assertTrue(state.drainScoreUpdates().isEmpty());
    }

    @Test
    void testLocalMoveQueuesLocalityUpdatesForEveryPeerPlayer() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));
        state.apply(new PositionEvent("first", new Position(2, 0), 1));
        state.apply(new PositionEvent("second", new Position(4, 0), 1));
        state.drainScoreUpdates();

        state.apply(new PositionEvent(LOCAL_NODE, new Position(1, 0), 1));

        List<PeerScoreUpdate> updates = state.drainScoreUpdates();
        assertEquals(2, updates.size());
        assertEquals(
                Set.of("first", "second"),
                updates.stream()
                        .map(PeerScoreUpdate::peerId)
                        .collect(Collectors.toSet()));
        assertEquals(
                Set.of(PeerMetric.LOCALITY),
                metrics(updates));
    }

    @Test
    void testLeavingPeerPlayerDropsPendingScoreUpdate() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));
        state.apply(new PositionEvent("peer", new Position(2, 0), 1));

        state.peerPlayerLeft("peer");

        assertTrue(state.drainScoreUpdates().isEmpty());
    }

    private static Set<PeerMetric> metrics(List<PeerScoreUpdate> updates) {
        return updates.stream()
                .map(PeerScoreUpdate::metric)
                .collect(Collectors.toSet());
    }
}
