//! Event dissemination implementations.

use std::future::Future;

use locap2p_config::GossipConfig;
use locap2p_core::{Event, NodeId};
use locap2p_network::Network;
use locap2p_scores::PeerMetric;

mod anti_entropy;
mod error;
mod event;
mod selection;

pub use anti_entropy::{AntiEntropyGossip, LocalityAntiEntropyGossip};
pub use error::GossipError;
pub use event::GossipEvent;

/// Abstraction over an event dissemination strategy.
pub trait Gossip: Send {
    /// Integrates an event into local state and disseminates it to peers.
    ///
    /// Implementations emit the event as [`GossipEvent::Event`] when it is
    /// newly integrated. Events that are already known are ignored.
    fn publish(&mut self, event: Event) -> impl Future<Output = Result<(), GossipError>> + Send;

    /// Waits for the next gossip event.
    fn next_event(&mut self) -> impl Future<Output = Option<GossipEvent>> + Send;

    /// Applies an application-provided score for a peer metric.
    fn set_peer_score(&mut self, metric: PeerMetric, node_id: NodeId, score: f64);
}

/// Starts the locality-weighted gossip implementation.
pub fn start(network: Network, config: &GossipConfig) -> Result<impl Gossip + use<>, GossipError> {
    LocalityAntiEntropyGossip::start(network, config.clone())
}
