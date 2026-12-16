package com.locap2p.demo;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;

import com.locap2p.demo.model.player.Player;
import com.locap2p.demo.model.player.Position;
import com.locap2p.demo.model.player.PositionEvent;
import com.locap2p.demo.model.score.PeerScoreUpdate;
import com.locap2p.demo.score.PeerMetric;
import com.locap2p.demo.score.PeerScores;

/**
 * Holds the local player, peer players, and membership known to the application.
 */
public final class ApplicationState {
    private static final long INITIAL_SEQ = 0;

    private final String localNodeId;
    private Player localPlayer;

    private final Map<String, Player> peerPlayers = new HashMap<>();
    private final Set<String> members = new HashSet<>();
    private final PeerScores scores = new PeerScores();
    private final Deque<PeerScoreUpdate> pendingScoreUpdates = new ArrayDeque<>();

    public ApplicationState(String localNodeId, Position initialPosition) {
        this.localNodeId = localNodeId;
        this.localPlayer = new Player(
            localNodeId,
            initialPosition,
            INITIAL_SEQ,
            System.nanoTime());
    }

    public synchronized Player localPlayer() {
        return localPlayer;
    }

    public synchronized Optional<Player> peerPlayer(String nodeId) {
        return Optional.ofNullable(peerPlayers.get(nodeId));
    }

    public synchronized List<Player> peerPlayers() {
        return peerPlayers.keySet().stream()
                .sorted()
                .map(peerPlayers::get)
                .toList();
    }

    public synchronized int memberCount() {
        return members.size();
    }

    public synchronized OptionalDouble score(PeerMetric metric, String nodeId) {
        return scores.score(metric, nodeId);
    }

    public synchronized Map<PeerMetric, Map<String, Double>> scoreSnapshot() {
        return scores.snapshot();
    }

    public synchronized List<PeerScoreUpdate> drainScoreUpdates() {
        List<PeerScoreUpdate> updates = List.copyOf(pendingScoreUpdates);
        pendingScoreUpdates.clear();
        return updates;
    }

    public synchronized boolean isLocal(String author) {
        return localNodeId.equals(author);
    }

    public synchronized void peerPlayerJoined(String nodeId) {
        if (!isLocal(nodeId)) {
            members.add(nodeId);
        }
    }

    public synchronized void peerPlayerLeft(String nodeId) {
        if (isLocal(nodeId)) {
            return;
        }

        members.remove(nodeId);
        peerPlayers.remove(nodeId);
        scores.peerPlayerLeft(nodeId);
        pendingScoreUpdates.removeIf(update -> update.peerId().equals(nodeId));
    }

    public synchronized boolean apply(PositionEvent event) {
        long nowNanos = System.nanoTime();

        if (isLocal(event.author())) {
            if (!localPlayer.accepts(event)) {
                return false;
            }

            localPlayer = localPlayer.updated(event, nowNanos);
            pendingScoreUpdates.addAll(
                    scores.onLocalPlayerMoved(localPlayer, peerPlayers.values()));
            return true;
        }

        Player currentPeerPlayer = peerPlayers.get(event.author());
        if (currentPeerPlayer != null && !currentPeerPlayer.accepts(event)) {
            return false;
        }

        Player updatedPeerPlayer = currentPeerPlayer == null
                ? new Player(event.author(), event.position(), event.seq(), nowNanos)
                : currentPeerPlayer.updated(event, nowNanos);
        peerPlayers.put(event.author(), updatedPeerPlayer);
        members.add(event.author());
        pendingScoreUpdates.addAll(
                scores.onPeerPlayerMoved(
                        localPlayer,
                        currentPeerPlayer,
                        updatedPeerPlayer));
        return true;
    }
}
