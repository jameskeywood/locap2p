use locap2p_config::GossipConfig;
use locap2p_core::{Event, NodeId};
use locap2p_network::Network;
use locap2p_scores::PeerMetric;

use crate::{Gossip, GossipError, GossipEvent, selection::SmoothWeightedSelector};

use super::engine::AntiEntropyEngine;

/// Anti-entropy gossip with locality-weighted peer selection.
pub struct LocalityAntiEntropyGossip {
    engine: AntiEntropyEngine<SmoothWeightedSelector>,
}

impl LocalityAntiEntropyGossip {
    /// Creates a locality-weighted anti-entropy gossip instance.
    pub fn start(network: Network, config: GossipConfig) -> Result<Self, GossipError> {
        AntiEntropyEngine::start(network, config, SmoothWeightedSelector::default())
            .map(|engine| Self { engine })
    }
}

impl Gossip for LocalityAntiEntropyGossip {
    async fn publish(&mut self, event: Event) -> Result<(), GossipError> {
        self.engine.publish(event).await
    }

    async fn next_event(&mut self) -> Option<GossipEvent> {
        self.engine.next_event().await
    }

    fn set_peer_score(&mut self, metric: PeerMetric, node_id: NodeId, score: f64) {
        self.engine.set_peer_score(metric, node_id, score);
    }
}
