package com.locap2p.demo.trust;

import java.util.HashMap;
import java.util.Map;

import com.locap2p.demo.model.player.Player;
import com.locap2p.demo.score.PeerScoreCalculator;

/**
 * Scores peers with a simple Beta reputation model.
 *
 * A fully observed one-cell move is rewarded. A movement that is impossible
 * for the number of sequence steps elapsed is penalised. Everything else is
 * treated as unobservable, so lost or delayed events do not count against a
 * peer.
 */
public final class TrustModel implements PeerScoreCalculator {
    private final Map<String, BetaReputation> reputations = new HashMap<>();

    /**
     * Observes one accepted peer movement.
     *
     * {@code previous} is null for the first event from that peer.
     */
    public void observe(Player previous, Player updated) {
        if (previous == null) {
            return;
        }

        long seqDelta = updated.seq() - previous.seq();
        if (seqDelta <= 0) {
            return;
        }

        long steps = Math.abs((long) updated.position().x() - previous.position().x())
                + Math.abs((long) updated.position().y() - previous.position().y());

        if (seqDelta == 1 && steps == 1) {
            reputation(updated.nodeId()).recordGood();
        } else if (steps > seqDelta) {
            reputation(updated.nodeId()).recordBad();
        }
    }

    @Override
    public double calculate(Player localPlayer, Player peerPlayer) {
        BetaReputation reputation = reputations.get(peerPlayer.nodeId());
        return reputation == null ? TrustScore.NEUTRAL : reputation.score();
    }

    public void peerLeft(String nodeId) {
        reputations.remove(nodeId);
    }

    private BetaReputation reputation(String nodeId) {
        return reputations.computeIfAbsent(nodeId, id -> new BetaReputation());
    }
}
