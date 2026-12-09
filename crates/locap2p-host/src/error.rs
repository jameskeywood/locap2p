use locap2p_gossip::GossipError;
use locap2p_network::NetworkError;
use thiserror::Error;

/// Errors returned while starting or driving the host.
#[derive(Debug, Error)]
pub enum HostError {
    #[error("failed to start network: {0}")]
    Network(#[from] NetworkError),

    #[error("failed to start gossip: {0}")]
    StartGossip(#[source] GossipError),

    #[error("failed to publish event: {0}")]
    Publish(#[from] GossipError),
}
