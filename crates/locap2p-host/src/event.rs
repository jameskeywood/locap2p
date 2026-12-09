use locap2p_core::{Event, NodeId};

/// Events surfaced to the application by the host.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum HostEvent {
    /// A newly integrated local or remote event.
    Event(Event),
    /// A peer joined the gossip network.
    PeerJoined(NodeId),
    /// A peer left the gossip network.
    PeerLeft(NodeId),
}
