package com.locap2p.demo.locality;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

import com.locap2p.demo.model.locality.LocalityEvent;
import com.locap2p.demo.model.player.Player;
import com.locap2p.demo.model.player.Position;

/**
 * Caches peer locality scores relative to the local player.
 *
 * Not thread safe.
 */
public final class LocalityTracker {
    private final Map<String, Double> scores = new HashMap<>();

    public List<LocalityEvent> localPlayerMoved(
            Position localPlayerPosition,
            Collection<Player> peerPlayers) {

        List<LocalityEvent> updates = new ArrayList<>(peerPlayers.size());

        for (Player peerPlayer : peerPlayers) {
            double score = LocalityScore.between(
                    localPlayerPosition,
                    peerPlayer.position());

            if (updateScore(peerPlayer.nodeId(), score)) {
                updates.add(new LocalityEvent(peerPlayer.nodeId(), score));
            }
        }

        return updates;
    }

    public List<LocalityEvent> peerPlayerMoved(
            Position localPlayerPosition,
            Player peerPlayer) {

        double score = LocalityScore.between(
                localPlayerPosition,
                peerPlayer.position());

        if (!updateScore(peerPlayer.nodeId(), score)) {
            return List.of();
        }

        return List.of(new LocalityEvent(peerPlayer.nodeId(), score));
    }

    public void peerPlayerLeft(String nodeId) {
        scores.remove(nodeId);
    }

    /**
     * Returns the cached score.
     *
     * Empty when the peer has no known position.
     */
    public OptionalDouble score(String nodeId) {
        Double score = scores.get(nodeId);
        return score == null ? OptionalDouble.empty() : OptionalDouble.of(score);
    }

    public Map<String, Double> snapshot() {
        return Map.copyOf(scores);
    }

    private boolean updateScore(String nodeId, double score) {
        Double previous = scores.put(nodeId, score);
        return previous == null || Double.compare(previous, score) != 0;
    }
}
