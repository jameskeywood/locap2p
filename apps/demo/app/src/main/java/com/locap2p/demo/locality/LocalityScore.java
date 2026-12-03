package com.locap2p.demo.locality;

import com.locap2p.demo.model.player.Position;

/**
 * Converts the distance between two positions into a locality score.
 */
public final class LocalityScore {
    // the distance at which locality is ~ 0.37
    private static final double LOCALITY_RADIUS = 20.0;

    private LocalityScore() {
    }

    public static double between(Position first, Position second) {
        return Math.exp(-first.distanceTo(second) / LOCALITY_RADIUS);
    }
}
