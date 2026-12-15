package com.locap2p.demo.score;

import com.locap2p.demo.model.player.Player;

/**
 * Calculates one peer's score for a metric.
 */
@FunctionalInterface
public interface PeerScoreCalculator {
    double calculate(Player localPlayer, Player peerPlayer);
}
