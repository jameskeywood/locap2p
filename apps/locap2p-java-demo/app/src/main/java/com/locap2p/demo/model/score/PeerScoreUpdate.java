package com.locap2p.demo.model.score;

import com.locap2p.demo.score.PeerMetric;

/**
 * A score that changed and should be sent to the framework.
 */
public record PeerScoreUpdate(PeerMetric metric, String peerId, double score) {
}
