package com.locap2p.demo.trust;

import com.locap2p.demo.model.player.Player;

/**
 * Calculates a trust score for a peer.
 *
 * Trust evaluation is not implemented yet; every peer is neutral.
 */
public final class TrustScore {
    /** Score assigned to peers without evidence for or against them. */
    public static final double NEUTRAL = 0.0;

    private TrustScore() {
    }

    public static double between(Player localPlayer, Player peerPlayer) {
        return NEUTRAL;
    }
}
