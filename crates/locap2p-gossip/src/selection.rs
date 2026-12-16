use std::collections::{BTreeSet, HashMap, HashSet};

use locap2p_core::NodeId;
use locap2p_scores::{PeerMetric, PeerScores};

/// Scale used by the default linear locality weight.
const LOCALITY_WEIGHT_SCALE: f64 = 8.0;

fn locality_weight(score: f64) -> f64 {
    1.0 + LOCALITY_WEIGHT_SCALE * score
}

/// A gossip exchange that requires a peer selection.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub(crate) enum Dissemination {
    Pull,
    Push,
}

/// Inputs shared by peer-selection policies.
#[derive(Debug, Clone, Copy)]
pub(crate) struct SelectionContext<'a> {
    pub(crate) operation: Dissemination,
    pub(crate) peers: &'a BTreeSet<NodeId>,
    pub(crate) fanout: usize,
    pub(crate) scores: &'a PeerScores,
}

/// Selects peers for one dissemination operation.
pub(crate) trait PeerSelector: Send {
    fn select(&mut self, context: SelectionContext<'_>) -> Vec<NodeId>;
}

/// Selects peers by rotating through the available set.
#[derive(Debug, Default)]
pub(crate) struct RoundRobinSelector {
    pull: RoundRobinCursor,
    push: RoundRobinCursor,
}

impl PeerSelector for RoundRobinSelector {
    fn select(&mut self, context: SelectionContext<'_>) -> Vec<NodeId> {
        let cursor = match context.operation {
            Dissemination::Pull => &mut self.pull,
            Dissemination::Push => &mut self.push,
        };

        cursor.select(context.peers, context.fanout)
    }
}

#[derive(Debug, Default)]
struct RoundRobinCursor {
    cursor: usize,
}

impl RoundRobinCursor {
    fn select(&mut self, peers: &BTreeSet<NodeId>, fanout: usize) -> Vec<NodeId> {
        if peers.is_empty() || fanout == 0 {
            return Vec::new();
        }

        let peers: Vec<NodeId> = peers.iter().cloned().collect();
        let start = self.cursor % peers.len();
        let count = fanout.min(peers.len());
        let selected = (0..count)
            .map(|offset| peers[(start + offset) % peers.len()].clone())
            .collect();

        self.cursor = (start + count) % peers.len();
        selected
    }
}

/// Selects peers with smooth weighted round-robin.
#[derive(Debug, Default)]
pub(crate) struct SmoothWeightedSelector {
    pull: SmoothWeightedState,
    push: SmoothWeightedState,
}

impl PeerSelector for SmoothWeightedSelector {
    fn select(&mut self, context: SelectionContext<'_>) -> Vec<NodeId> {
        let state = match context.operation {
            Dissemination::Pull => &mut self.pull,
            Dissemination::Push => &mut self.push,
        };

        state.select(context.peers, context.fanout, context.scores)
    }
}

#[derive(Debug, Default)]
struct SmoothWeightedState {
    current: HashMap<NodeId, f64>,
}

impl SmoothWeightedState {
    fn select(
        &mut self,
        peers: &BTreeSet<NodeId>,
        fanout: usize,
        scores: &PeerScores,
    ) -> Vec<NodeId> {
        if peers.is_empty() || fanout == 0 {
            return Vec::new();
        }

        self.current.retain(|peer, _| peers.contains(peer));

        let weights: Vec<(NodeId, f64)> = peers
            .iter()
            .map(|peer| {
                (
                    peer.clone(),
                    locality_weight(scores.score(PeerMetric::Locality, peer)),
                )
            })
            .collect();
        let total_weight: f64 = weights.iter().map(|(_, weight)| weight).sum();
        let count = fanout.min(weights.len());
        let mut selected = Vec::with_capacity(count);
        let mut selected_peers = HashSet::with_capacity(count);

        // Smooth weighted round-robin: accrue weight, take the highest
        // balance, then subtract the total weight. Selected peers are excluded
        // from this batch but keep their balance for later rounds.
        for _ in 0..count {
            for (peer, weight) in &weights {
                *self.current.entry(peer.clone()).or_insert(0.0) += weight;
            }

            let mut best: Option<(&NodeId, f64)> = None;
            for (peer, _) in &weights {
                if selected_peers.contains(peer) {
                    continue;
                }

                let value = self.current.get(peer).copied().unwrap_or(0.0);
                if best.is_none_or(|(_, best_value)| value > best_value) {
                    best = Some((peer, value));
                }
            }

            let Some((peer, _)) = best else {
                break;
            };

            if let Some(current) = self.current.get_mut(peer) {
                *current -= total_weight;
            }
            selected_peers.insert(peer.clone());
            selected.push(peer.clone());
        }

        selected
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn peers() -> BTreeSet<NodeId> {
        BTreeSet::from([
            NodeId::from("node-a"),
            NodeId::from("node-b"),
            NodeId::from("node-c"),
        ])
    }

    fn context<'a>(
        operation: Dissemination,
        peers: &'a BTreeSet<NodeId>,
        fanout: usize,
        scores: &'a PeerScores,
    ) -> SelectionContext<'a> {
        SelectionContext {
            operation,
            peers,
            fanout,
            scores,
        }
    }

    #[test]
    fn round_robin_rotates_through_peers() {
        let peers = peers();
        let scores = PeerScores::default();
        let mut selector = RoundRobinSelector::default();

        assert_eq!(
            selector.select(context(Dissemination::Pull, &peers, 2, &scores)),
            vec![NodeId::from("node-a"), NodeId::from("node-b")]
        );
        assert_eq!(
            selector.select(context(Dissemination::Pull, &peers, 2, &scores)),
            vec![NodeId::from("node-c"), NodeId::from("node-a")]
        );
        assert_eq!(
            selector.select(context(Dissemination::Pull, &peers, 2, &scores)),
            vec![NodeId::from("node-b"), NodeId::from("node-c")]
        );
    }

    #[test]
    fn round_robin_keeps_pull_and_push_state_separate() {
        let peers = peers();
        let scores = PeerScores::default();
        let mut selector = RoundRobinSelector::default();

        assert_eq!(
            selector.select(context(Dissemination::Pull, &peers, 2, &scores)),
            vec![NodeId::from("node-a"), NodeId::from("node-b")]
        );
        assert_eq!(
            selector.select(context(Dissemination::Push, &peers, 2, &scores)),
            vec![NodeId::from("node-a"), NodeId::from("node-b")]
        );
        assert_eq!(
            selector.select(context(Dissemination::Pull, &peers, 2, &scores)),
            vec![NodeId::from("node-c"), NodeId::from("node-a")]
        );
    }

    #[test]
    fn round_robin_handles_empty_peers_and_zero_fanout() {
        let scores = PeerScores::default();
        let mut selector = RoundRobinSelector::default();

        assert!(
            selector
                .select(context(Dissemination::Pull, &BTreeSet::new(), 2, &scores))
                .is_empty()
        );

        let peers = BTreeSet::from([NodeId::from("node-a")]);
        assert!(
            selector
                .select(context(Dissemination::Pull, &peers, 0, &scores))
                .is_empty()
        );
    }

    #[test]
    fn smooth_weighted_with_equal_scores_matches_round_robin() {
        let peers = peers();
        let scores = PeerScores::default();
        let mut selector = SmoothWeightedSelector::default();

        assert_eq!(
            selector.select(context(Dissemination::Pull, &peers, 2, &scores)),
            vec![NodeId::from("node-a"), NodeId::from("node-b")]
        );
        assert_eq!(
            selector.select(context(Dissemination::Pull, &peers, 2, &scores)),
            vec![NodeId::from("node-c"), NodeId::from("node-a")]
        );
        assert_eq!(
            selector.select(context(Dissemination::Pull, &peers, 2, &scores)),
            vec![NodeId::from("node-b"), NodeId::from("node-c")]
        );
    }

    #[test]
    fn smooth_weighted_favours_higher_locality() {
        let peers = peers();
        let mut scores = PeerScores::default();
        scores.set(PeerMetric::Locality, NodeId::from("node-a"), 1.0);
        scores.set(PeerMetric::Locality, NodeId::from("node-b"), 0.5);
        scores.set(PeerMetric::Locality, NodeId::from("node-c"), 0.0);
        let mut selector = SmoothWeightedSelector::default();
        let mut selected_counts = HashMap::new();

        for _ in 0..15 {
            let selected = selector.select(context(Dissemination::Pull, &peers, 1, &scores));
            *selected_counts.entry(selected[0].clone()).or_insert(0) += 1;
        }

        assert_eq!(selected_counts[&NodeId::from("node-a")], 9);
        assert_eq!(selected_counts[&NodeId::from("node-b")], 5);
        assert_eq!(selected_counts[&NodeId::from("node-c")], 1);
    }

    #[test]
    fn smooth_weighted_ignores_trust() {
        let peers = BTreeSet::from([NodeId::from("node-a"), NodeId::from("node-b")]);
        let mut scores = PeerScores::default();
        scores.set(PeerMetric::Trust, NodeId::from("node-a"), 1.0);
        scores.set(PeerMetric::Trust, NodeId::from("node-b"), -1.0);
        let mut selector = SmoothWeightedSelector::default();

        assert_eq!(
            selector.select(context(Dissemination::Pull, &peers, 1, &scores)),
            vec![NodeId::from("node-a")]
        );
        assert_eq!(
            selector.select(context(Dissemination::Pull, &peers, 1, &scores)),
            vec![NodeId::from("node-b")]
        );
    }

    #[test]
    fn smooth_weighted_still_selects_zero_score_peer() {
        let peers = BTreeSet::from([NodeId::from("node-a"), NodeId::from("node-b")]);
        let mut scores = PeerScores::default();
        scores.set(PeerMetric::Locality, NodeId::from("node-a"), 1.0);
        scores.set(PeerMetric::Locality, NodeId::from("node-b"), 0.0);
        let mut selector = SmoothWeightedSelector::default();
        let mut selected_counts = HashMap::new();

        for _ in 0..10 {
            let selected = selector.select(context(Dissemination::Pull, &peers, 1, &scores));
            *selected_counts.entry(selected[0].clone()).or_insert(0) += 1;
        }

        assert_eq!(selected_counts[&NodeId::from("node-a")], 9);
        assert_eq!(selected_counts[&NodeId::from("node-b")], 1);
    }

    #[test]
    fn smooth_weighted_never_selects_a_peer_twice_in_one_batch() {
        let peers = peers();
        let scores = PeerScores::default();
        let mut selector = SmoothWeightedSelector::default();

        let selected = selector.select(context(Dissemination::Pull, &peers, 3, &scores));
        let unique: HashSet<NodeId> = selected.iter().cloned().collect();

        assert_eq!(selected.len(), 3);
        assert_eq!(unique.len(), 3);
    }

    #[test]
    fn smooth_weighted_keeps_pull_and_push_state_separate() {
        let peers = peers();
        let scores = PeerScores::default();
        let mut selector = SmoothWeightedSelector::default();

        assert_eq!(
            selector.select(context(Dissemination::Pull, &peers, 2, &scores)),
            vec![NodeId::from("node-a"), NodeId::from("node-b")]
        );
        assert_eq!(
            selector.select(context(Dissemination::Push, &peers, 2, &scores)),
            vec![NodeId::from("node-a"), NodeId::from("node-b")]
        );
        assert_eq!(
            selector.select(context(Dissemination::Pull, &peers, 2, &scores)),
            vec![NodeId::from("node-c"), NodeId::from("node-a")]
        );
    }
}
