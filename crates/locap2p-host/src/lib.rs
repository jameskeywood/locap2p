//! In-process host facade for locap2p applications.
//!
//! A Rust application owns a [`Host`] and drives it from its own async runtime.
//! Applications written in other languages use the `locap2p-ipc-host` binary,
//! which adapts this same API to newline-delimited JSON over a Unix socket.

mod author;
mod error;
mod event;
mod host;

pub use error::HostError;
pub use event::HostEvent;
pub use host::Host;

pub use locap2p_config::FrameworkConfig;
pub use locap2p_core::{Event, EventId, NodeId};

use locap2p_gossip::{Gossip, start as start_gossip};
use locap2p_network::Network;

/// Starts the network and gossip layers and returns a host ready to publish.
pub fn start(config: &FrameworkConfig) -> Result<Host<impl Gossip + use<>>, HostError> {
    let network = Network::start(config)?;
    let node_id = network.local_node_id();
    let gossip = start_gossip(network, &config.gossip).map_err(HostError::StartGossip)?;

    Ok(Host::new(node_id, gossip))
}

#[cfg(test)]
mod tests {
    use serde_json::json;
    use tempfile::TempDir;

    use super::*;

    fn config(directory: &TempDir) -> FrameworkConfig {
        serde_json::from_value(json!({
            "schema_version": 1,
            "application": {
                "id": "locap2p-test/1",
                "session": "test"
            },
            "identity": {
                "path": directory.path().join("node.key")
            },
            "network": {
                "listen_addrs": [],
                "request_timeout_ms": 1000,
                "enable_mdns": false
            },
            "discovery": {
                "bootstrap": []
            },
            "connectivity": {
                "relay": [],
                "reserve_relay": false,
                "prefer_direct": true,
                "enable_dcutr": false
            },
            "gossip": {
                "sync_interval_ms": 1000,
                "fanout": 3,
                "max_events_per_response": 64,
                "membership_ttl_ms": 10000,
                "expiry_grace_ms": 1000,
                "event_lifetime_ms": null
            }
        }))
        .unwrap()
    }

    #[tokio::test]
    async fn start_publishes_and_returns_the_local_event() {
        let directory = tempfile::tempdir().unwrap();
        let config = config(&directory);
        let mut host = start(&config).unwrap();
        let node_id = host.node_id().clone();

        let event = host.publish(json!({ "message": "hello" })).await.unwrap();

        assert_eq!(event.author(), &node_id);
        assert_eq!(event.seq(), 1);

        match host.next_event().await {
            Some(HostEvent::Event(received)) => assert_eq!(received, event),
            other => panic!("expected event, got {other:?}"),
        }
    }
}
