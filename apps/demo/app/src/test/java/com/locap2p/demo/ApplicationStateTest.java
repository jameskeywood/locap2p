package com.locap2p.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.locap2p.demo.locality.LocalityScore;
import com.locap2p.demo.model.locality.LocalityEvent;
import com.locap2p.demo.model.player.Player;
import com.locap2p.demo.model.player.Position;
import com.locap2p.demo.model.player.PositionEvent;

class ApplicationStateTest {
    private static final String LOCAL_NODE = "local";

    @Test
    void startsWithLocalPlayer() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));

        Player localPlayer = state.localPlayer();

        assertEquals(LOCAL_NODE, localPlayer.nodeId());
        assertEquals(new Position(0, 0), localPlayer.position());
        assertEquals(0, localPlayer.seq());
    }

    @Test
    void appliesNewerLocalEvents() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));

        assertTrue(state.apply(
                new PositionEvent(LOCAL_NODE, new Position(1, 1), 1)));
        assertFalse(state.apply(
                new PositionEvent(LOCAL_NODE, new Position(0, 0), 0)));
        assertEquals(new Position(1, 1), state.localPlayer().position());
    }

    @Test
    void tracksRemotePlayersIndependently() {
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
    void peerPlayersExposeTheirOwnState() {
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
    void peerPlayersAreOrderedByNodeId() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));
        state.apply(new PositionEvent("peer-b", new Position(0, 0), 1));
        state.apply(new PositionEvent("peer-a", new Position(0, 0), 1));

        assertEquals(
                List.of("peer-a", "peer-b"),
                state.peerPlayers().stream().map(Player::nodeId).toList());
    }

    @Test
    void joinedPeerPlayerWithoutPositionIsOnlyAMember() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));
        state.peerPlayerJoined("peer");

        assertTrue(state.peerPlayers().isEmpty());
        assertTrue(state.peerPlayer("peer").isEmpty());
        assertEquals(1, state.memberCount());
    }

    @Test
    void leavingPeerPlayerIsRemovedFromState() {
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
    void tracksLocalityForKnownPeerPlayersOnly() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));
        state.peerPlayerJoined("unknown");
        state.apply(new PositionEvent("peer", new Position(2, 0), 1));

        assertTrue(state.localityScore("unknown").isEmpty());
        assertTrue(state.localityScore("peer").isPresent());
        assertEquals(
                LocalityScore.between(new Position(0, 0), new Position(2, 0)),
                state.localityScore("peer").orElseThrow());
    }

    @Test
    void localPlayerMoveRecalculatesPeerPlayerLocality() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));
        state.apply(new PositionEvent("peer", new Position(2, 0), 1));

        state.apply(new PositionEvent(LOCAL_NODE, new Position(1, 0), 1));

        assertEquals(
                LocalityScore.between(new Position(1, 0), new Position(2, 0)),
                state.localityScore("peer").orElseThrow());
    }

    @Test
    void leavingPeerPlayerRemovesLocality() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));
        state.apply(new PositionEvent("peer", new Position(2, 0), 1));

        state.peerPlayerLeft("peer");

        assertTrue(state.localityScore("peer").isEmpty());
    }

    @Test
    void peerMoveQueuesLocalityUpdateOnce() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));

        state.apply(new PositionEvent("peer", new Position(2, 0), 1));

        List<LocalityEvent> updates = state.drainLocalityUpdates();
        assertEquals(1, updates.size());
        assertEquals("peer", updates.get(0).peerId());
        assertTrue(state.drainLocalityUpdates().isEmpty());
    }

    @Test
    void localMoveQueuesUpdatesForEveryPeerPlayer() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));
        state.apply(new PositionEvent("first", new Position(2, 0), 1));
        state.apply(new PositionEvent("second", new Position(4, 0), 1));
        state.drainLocalityUpdates();

        state.apply(new PositionEvent(LOCAL_NODE, new Position(1, 0), 1));

        List<LocalityEvent> updates = state.drainLocalityUpdates();
        assertEquals(2, updates.size());
        assertEquals(Set.of("first", "second"), updates.stream()
                .map(LocalityEvent::peerId)
                .collect(Collectors.toSet()));
    }

    @Test
    void leavingPeerPlayerDropsPendingLocalityUpdate() {
        ApplicationState state = new ApplicationState(LOCAL_NODE, new Position(0, 0));
        state.apply(new PositionEvent("peer", new Position(2, 0), 1));

        state.peerPlayerLeft("peer");

        assertTrue(state.drainLocalityUpdates().isEmpty());
    }
}
