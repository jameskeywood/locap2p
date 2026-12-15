package com.locap2p.demo.score;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;

import com.locap2p.demo.locality.LocalityScore;
import com.locap2p.demo.model.player.Player;
import com.locap2p.demo.model.score.PeerScoreUpdate;
import com.locap2p.demo.trust.TrustModel;

/**
 * Holds every application-defined peer score.
 *
 * Trigger methods decide which metrics are re-evaluated for each application
 * event.
 */
public final class PeerScores {
    private final TrustModel trust = new TrustModel();
    private final Map<PeerMetric, PeerScoreTracker> trackers =
            new EnumMap<>(PeerMetric.class);

    public PeerScores() {
        trackers.put(PeerMetric.LOCALITY, new PeerScoreTracker(
                PeerMetric.LOCALITY,
                (localPlayer, peerPlayer) -> LocalityScore.between(
                        localPlayer.position(),
                        peerPlayer.position())));

        trackers.put(PeerMetric.TRUST, new PeerScoreTracker(PeerMetric.TRUST, trust));
    }

    PeerScores(PeerScoreTracker locality, PeerScoreTracker trustTracker) {
        trackers.put(PeerMetric.LOCALITY, Objects.requireNonNull(locality, "locality"));
        trackers.put(PeerMetric.TRUST, Objects.requireNonNull(trustTracker, "trust"));
    }

    /**
     * Re-evaluates locality for every known peer after the local player moves.
     */
    public List<PeerScoreUpdate> onLocalPlayerMoved(
            Player localPlayer,
            Collection<Player> peerPlayers) {

        return tracker(PeerMetric.LOCALITY).evaluateAll(localPlayer, peerPlayers);
    }

    /**
     * Re-evaluates every metric for a peer after that peer moves.
     */
    public List<PeerScoreUpdate> onPeerPlayerMoved(
            Player localPlayer,
            Player previousPeerPlayer,
            Player peerPlayer) {

        trust.observe(previousPeerPlayer, peerPlayer);

        List<PeerScoreUpdate> updates = new ArrayList<>();
        updates.addAll(tracker(PeerMetric.LOCALITY).evaluate(localPlayer, peerPlayer));
        updates.addAll(tracker(PeerMetric.TRUST).evaluate(localPlayer, peerPlayer));
        return updates;
    }

    public void peerPlayerLeft(String nodeId) {
        trust.peerLeft(nodeId);
        trackers.values().forEach(tracker -> tracker.peerPlayerLeft(nodeId));
    }

    public OptionalDouble score(PeerMetric metric, String nodeId) {
        return tracker(metric).score(nodeId);
    }

    public Map<PeerMetric, Map<String, Double>> snapshot() {
        Map<PeerMetric, Map<String, Double>> snapshot = new EnumMap<>(PeerMetric.class);

        trackers.forEach(
                (metric, tracker) -> snapshot.put(metric, tracker.snapshot()));

        return Map.copyOf(snapshot);
    }

    private PeerScoreTracker tracker(PeerMetric metric) {
        return Objects.requireNonNull(trackers.get(metric), "unknown metric");
    }
}
