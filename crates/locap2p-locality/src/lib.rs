//! Application-defined locality scores for peers.
//!
//! Locality is a local, directional hint supplied by the application. The
//! framework treats the values as authoritative and expects them to be in
//! `[0, 1]`; this crate does not validate them.

use std::collections::HashMap;

use locap2p_core::NodeId;

/// Default locality assigned to peers without an explicit score.
pub const DEFAULT_LOCALITY_SCORE: f64 = 0.5;

/// Scale used by the default linear locality weight.
pub const LOCALITY_WEIGHT_SCALE: f64 = 8.0;

/// Application-provided locality scores, keyed by peer.
#[derive(Debug, Clone, Default)]
pub struct LocalityScores {
    scores: HashMap<NodeId, f64>,
}

impl LocalityScores {
    /// Returns the score for `peer`, or the default when no score is known.
    #[must_use]
    pub fn score(&self, peer: &NodeId) -> f64 {
        self.scores
            .get(peer)
            .copied()
            .unwrap_or(DEFAULT_LOCALITY_SCORE)
    }

    /// Stores the application-supplied score for `peer`.
    pub fn set(&mut self, peer: NodeId, score: f64) {
        self.scores.insert(peer, score);
    }

    /// Removes a peer's score, falling back to the default afterwards.
    pub fn remove(&mut self, peer: &NodeId) -> Option<f64> {
        self.scores.remove(peer)
    }
}

/// Default score-to-weight mapping used by locality-aware selection.
#[must_use]
pub fn locality_weight(score: f64) -> f64 {
    1.0 + LOCALITY_WEIGHT_SCALE * score
}

#[cfg(test)]
mod tests {
    use super::*;

    fn peer(value: &str) -> NodeId {
        NodeId::from(value)
    }

    #[test]
    fn unknown_peer_uses_default_score() {
        let scores = LocalityScores::default();

        assert_eq!(scores.score(&peer("peer")), DEFAULT_LOCALITY_SCORE);
    }

    #[test]
    fn stored_score_replaces_default() {
        let mut scores = LocalityScores::default();
        scores.set(peer("peer"), 0.82);

        assert_eq!(scores.score(&peer("peer")), 0.82);
    }

    #[test]
    fn later_score_overwrites_earlier_score() {
        let mut scores = LocalityScores::default();
        scores.set(peer("peer"), 0.2);
        scores.set(peer("peer"), 0.9);

        assert_eq!(scores.score(&peer("peer")), 0.9);
    }

    #[test]
    fn removing_score_restores_default() {
        let mut scores = LocalityScores::default();
        scores.set(peer("peer"), 0.9);

        assert_eq!(scores.remove(&peer("peer")), Some(0.9));
        assert_eq!(scores.score(&peer("peer")), DEFAULT_LOCALITY_SCORE);
    }

    #[test]
    fn values_are_stored_without_validation() {
        let mut scores = LocalityScores::default();
        scores.set(peer("peer"), 2.5);

        assert_eq!(scores.score(&peer("peer")), 2.5);
    }

    #[test]
    fn weight_is_linear_in_score() {
        assert_eq!(locality_weight(0.0), 1.0);
        assert_eq!(locality_weight(0.5), 5.0);
        assert_eq!(locality_weight(1.0), 9.0);
    }
}
