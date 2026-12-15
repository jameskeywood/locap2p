use locap2p_core::{Event, NodeId};
use locap2p_gossip::{Gossip, GossipEvent};
use locap2p_scores::PeerMetric;
use serde_json::Value;

use crate::{author::EventAuthor, error::HostError, event::HostEvent};

/// Application-facing handle for a running locap2p node.
pub struct Host<G: Gossip> {
    author: EventAuthor,
    gossip: G,
}

impl<G: Gossip> Host<G> {
    pub(crate) fn new(node_id: NodeId, gossip: G) -> Self {
        Self {
            author: EventAuthor::new(node_id),
            gossip,
        }
    }

    /// Returns this node's identity.
    pub fn node_id(&self) -> &NodeId {
        self.author.node_id()
    }

    /// Authors an event, integrates it locally, and returns it.
    ///
    /// Remote delivery is asynchronous; the returned event is not a delivery
    /// acknowledgement.
    pub async fn publish(&mut self, payload: Value) -> Result<Event, HostError> {
        let event = self.author.create(payload);
        self.gossip.publish(event.clone()).await?;
        Ok(event)
    }

    /// Waits for the next event from the gossip layer.
    pub async fn next_event(&mut self) -> Option<HostEvent> {
        match self.gossip.next_event().await? {
            GossipEvent::Event(event) => Some(HostEvent::Event(event)),
            GossipEvent::PeerJoined(node_id) => Some(HostEvent::PeerJoined(node_id)),
            GossipEvent::PeerLeft(node_id) => Some(HostEvent::PeerLeft(node_id)),
        }
    }

    /// Applies an application-provided locality score for a peer.
    pub fn set_locality(&mut self, node_id: NodeId, score: f64) {
        self.gossip
            .set_peer_score(PeerMetric::Locality, node_id, score);
    }

    /// Applies an application-provided trust score for a peer.
    pub fn set_trust(&mut self, node_id: NodeId, score: f64) {
        self.gossip
            .set_peer_score(PeerMetric::Trust, node_id, score);
    }
}

#[cfg(test)]
mod tests {
    use std::collections::VecDeque;

    use locap2p_gossip::GossipError;
    use serde_json::json;

    use super::*;

    #[derive(Default)]
    struct FakeGossip {
        published: Vec<Event>,
        events: VecDeque<GossipEvent>,
        peer_scores: Vec<(PeerMetric, NodeId, f64)>,
    }

    impl Gossip for FakeGossip {
        async fn publish(&mut self, event: Event) -> Result<(), GossipError> {
            self.published.push(event);
            Ok(())
        }

        async fn next_event(&mut self) -> Option<GossipEvent> {
            self.events.pop_front()
        }

        fn set_peer_score(&mut self, metric: PeerMetric, node_id: NodeId, score: f64) {
            self.peer_scores.push((metric, node_id, score));
        }
    }

    #[tokio::test]
    async fn publish_authors_and_forwards_an_event() {
        let mut host = Host::new(NodeId::from("node-a"), FakeGossip::default());

        let event = host.publish(json!({ "message": "hello" })).await.unwrap();

        assert_eq!(event.author(), host.node_id());
        assert_eq!(event.seq(), 1);
        assert_eq!(host.gossip.published, vec![event]);
    }

    #[tokio::test]
    async fn next_event_maps_every_gossip_event() {
        let event = Event::new(NodeId::from("node-b"), 1, json!({ "x": 1 }), 10);
        let mut gossip = FakeGossip::default();
        gossip.events.push_back(GossipEvent::Event(event.clone()));
        gossip
            .events
            .push_back(GossipEvent::PeerJoined(NodeId::from("node-b")));
        gossip
            .events
            .push_back(GossipEvent::PeerLeft(NodeId::from("node-b")));
        let mut host = Host::new(NodeId::from("node-a"), gossip);

        assert_eq!(host.next_event().await, Some(HostEvent::Event(event)));
        assert_eq!(
            host.next_event().await,
            Some(HostEvent::PeerJoined(NodeId::from("node-b")))
        );
        assert_eq!(
            host.next_event().await,
            Some(HostEvent::PeerLeft(NodeId::from("node-b")))
        );
    }

    #[tokio::test]
    async fn set_locality_is_forwarded() {
        let mut host = Host::new(NodeId::from("node-a"), FakeGossip::default());
        let peer = NodeId::from("node-b");

        host.set_locality(peer.clone(), 0.8);

        assert_eq!(
            host.gossip.peer_scores,
            vec![(PeerMetric::Locality, peer, 0.8)]
        );
    }

    #[tokio::test]
    async fn set_trust_is_forwarded() {
        let mut host = Host::new(NodeId::from("node-a"), FakeGossip::default());
        let peer = NodeId::from("node-b");

        host.set_trust(peer.clone(), -0.4);

        assert_eq!(
            host.gossip.peer_scores,
            vec![(PeerMetric::Trust, peer, -0.4)]
        );
    }
}
