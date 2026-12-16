//! Application-defined peer scores.
//!
//! Locality and trust are local, directional hints supplied by the
//! application. The framework treats the values as authoritative and stores
//! them without validation.

use std::collections::HashMap;

use locap2p_core::NodeId;

/// Default locality assigned to peers without an explicit score.
pub const DEFAULT_LOCALITY_SCORE: f64 = 0.5;

/// Default trust assigned to peers without an explicit score.
pub const DEFAULT_TRUST_SCORE: f64 = 0.0;

/// A kind of score maintained for each peer.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum PeerMetric {
    /// Locality: expected in `[0, 1]`.
    Locality,
    /// Trust: expected in `[-1, 1]`.
    Trust,
}

impl PeerMetric {
    /// Returns the score used when a peer has no explicit value.
    #[must_use]
    pub const fn default_score(self) -> f64 {
        match self {
            Self::Locality => DEFAULT_LOCALITY_SCORE,
            Self::Trust => DEFAULT_TRUST_SCORE,
        }
    }
}

/// Application-provided scores for every peer metric.
#[derive(Debug, Clone, Default)]
pub struct PeerScores {
    locality: HashMap<NodeId, f64>,
    trust: HashMap<NodeId, f64>,
}

impl PeerScores {
    /// Returns the score for `peer`, or the metric's default when none is known.
    #[must_use]
    pub fn score(&self, metric: PeerMetric, peer: &NodeId) -> f64 {
        self.scores(metric)
            .get(peer)
            .copied()
            .unwrap_or_else(|| metric.default_score())
    }

    /// Stores the application-supplied score for `peer`.
    pub fn set(&mut self, metric: PeerMetric, peer: NodeId, score: f64) {
        self.scores_mut(metric).insert(peer, score);
    }

    /// Removes all scores held for `peer`.
    pub fn remove_peer(&mut self, peer: &NodeId) {
        self.locality.remove(peer);
        self.trust.remove(peer);
    }

    fn scores(&self, metric: PeerMetric) -> &HashMap<NodeId, f64> {
        match metric {
            PeerMetric::Locality => &self.locality,
            PeerMetric::Trust => &self.trust,
        }
    }

    fn scores_mut(&mut self, metric: PeerMetric) -> &mut HashMap<NodeId, f64> {
        match metric {
            PeerMetric::Locality => &mut self.locality,
            PeerMetric::Trust => &mut self.trust,
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn peer(value: &str) -> NodeId {
        NodeId::from(value)
    }

    #[test]
    fn unknown_peer_uses_metric_defaults() {
        let scores = PeerScores::default();

        assert_eq!(
            scores.score(PeerMetric::Locality, &peer("peer")),
            DEFAULT_LOCALITY_SCORE
        );
        assert_eq!(
            scores.score(PeerMetric::Trust, &peer("peer")),
            DEFAULT_TRUST_SCORE
        );
    }

    #[test]
    fn stored_score_replaces_default() {
        let mut scores = PeerScores::default();
        scores.set(PeerMetric::Locality, peer("peer"), 0.82);

        assert_eq!(scores.score(PeerMetric::Locality, &peer("peer")), 0.82);
    }

    #[test]
    fn later_score_overwrites_earlier_score() {
        let mut scores = PeerScores::default();
        scores.set(PeerMetric::Locality, peer("peer"), 0.2);
        scores.set(PeerMetric::Locality, peer("peer"), 0.9);

        assert_eq!(scores.score(PeerMetric::Locality, &peer("peer")), 0.9);
    }

    #[test]
    fn metrics_are_independent() {
        let mut scores = PeerScores::default();
        scores.set(PeerMetric::Locality, peer("peer"), 0.9);
        scores.set(PeerMetric::Trust, peer("peer"), -0.4);

        assert_eq!(scores.score(PeerMetric::Locality, &peer("peer")), 0.9);
        assert_eq!(scores.score(PeerMetric::Trust, &peer("peer")), -0.4);
    }

    #[test]
    fn removing_peer_restores_defaults_for_every_metric() {
        let mut scores = PeerScores::default();
        scores.set(PeerMetric::Locality, peer("peer"), 0.9);
        scores.set(PeerMetric::Trust, peer("peer"), -0.4);

        scores.remove_peer(&peer("peer"));

        assert_eq!(
            scores.score(PeerMetric::Locality, &peer("peer")),
            DEFAULT_LOCALITY_SCORE
        );
        assert_eq!(
            scores.score(PeerMetric::Trust, &peer("peer")),
            DEFAULT_TRUST_SCORE
        );
    }

    #[test]
    fn values_are_stored_without_validation() {
        let mut scores = PeerScores::default();
        scores.set(PeerMetric::Locality, peer("peer"), 2.5);
        scores.set(PeerMetric::Trust, peer("peer"), 2.5);

        assert_eq!(scores.score(PeerMetric::Locality, &peer("peer")), 2.5);
        assert_eq!(scores.score(PeerMetric::Trust, &peer("peer")), 2.5);
    }
}
