package com.locap2p.demo.score;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;

import com.locap2p.demo.model.player.Player;
import com.locap2p.demo.model.score.PeerScoreUpdate;

/**
 * Caches one metric's peer scores and emits updates when they change.
 *
 * Not thread safe.
 */
public final class PeerScoreTracker {
    private final PeerMetric metric;
    private final PeerScoreCalculator calculator;
    private final Map<String, Double> scores = new HashMap<>();

    public PeerScoreTracker(PeerMetric metric, PeerScoreCalculator calculator) {
        this.metric = Objects.requireNonNull(metric, "metric");
        this.calculator = Objects.requireNonNull(calculator, "calculator");
    }

    public List<PeerScoreUpdate> evaluate(Player localPlayer, Player peerPlayer) {
        double score = calculator.calculate(localPlayer, peerPlayer);

        if (!updateScore(peerPlayer.nodeId(), score)) {
            return List.of();
        }

        return List.of(new PeerScoreUpdate(metric, peerPlayer.nodeId(), score));
    }

    public List<PeerScoreUpdate> evaluateAll(
            Player localPlayer,
            Collection<Player> peerPlayers) {

        List<PeerScoreUpdate> updates = new ArrayList<>(peerPlayers.size());

        for (Player peerPlayer : peerPlayers) {
            updates.addAll(evaluate(localPlayer, peerPlayer));
        }

        return updates;
    }

    public void peerPlayerLeft(String nodeId) {
        scores.remove(nodeId);
    }

    /**
     * Returns the cached score.
     *
     * Empty when the peer has not been evaluated.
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
