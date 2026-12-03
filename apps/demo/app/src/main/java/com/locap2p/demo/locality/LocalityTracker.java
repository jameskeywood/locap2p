package com.locap2p.demo.locality;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalDouble;

import com.locap2p.demo.model.player.Player;
import com.locap2p.demo.model.player.Position;

/**
 * Caches each peer player's locality score relative to the local player.
 *
 * <p>A missing score means the peer player has no known position yet; it is
 * distinct from a score of {@code 0.0}, which means the peer player is
 * infinitely far away.
 *
 * <p>This class is not thread-safe. Callers must provide their own
 * synchronisation.
 */
public final class LocalityTracker {
    private final Map<String, Double> scores = new HashMap<>();

    public void localPlayerMoved(
            Position localPlayerPosition,
            Collection<Player> peerPlayers) {

        for (Player peerPlayer : peerPlayers) {
            scores.put(
                    peerPlayer.nodeId(),
                    LocalityScore.between(localPlayerPosition, peerPlayer.position()));
        }
    }

    public void peerPlayerMoved(Position localPlayerPosition, Player peerPlayer) {
        scores.put(
                peerPlayer.nodeId(),
                LocalityScore.between(localPlayerPosition, peerPlayer.position()));
    }

    public void peerPlayerLeft(String nodeId) {
        scores.remove(nodeId);
    }

    public OptionalDouble score(String nodeId) {
        Double score = scores.get(nodeId);
        return score == null ? OptionalDouble.empty() : OptionalDouble.of(score);
    }

    public Map<String, Double> snapshot() {
        return Map.copyOf(scores);
    }
}
