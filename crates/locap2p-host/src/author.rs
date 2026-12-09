use locap2p_core::{Event, NodeId};
use serde_json::Value;

/// Creates locally authored events with monotonic sequence numbers.
pub(crate) struct EventAuthor {
    node_id: NodeId,
    next_seq: u64,
}

impl EventAuthor {
    pub(crate) fn new(node_id: NodeId) -> Self {
        Self {
            node_id,
            next_seq: 0,
        }
    }

    pub(crate) fn node_id(&self) -> &NodeId {
        &self.node_id
    }

    pub(crate) fn create(&mut self, payload: Value) -> Event {
        self.next_seq = self.next_seq.saturating_add(1);
        Event::new(self.node_id.clone(), self.next_seq, payload, now_nanos())
    }
}

fn now_nanos() -> u64 {
    std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|duration| duration.as_nanos() as u64)
        .unwrap_or_default()
}

#[cfg(test)]
mod tests {
    use serde_json::json;

    use super::*;

    #[test]
    fn creates_events_with_monotonic_sequences() {
        let mut author = EventAuthor::new(NodeId::from("node-a"));

        let first = author.create(json!({ "x": 1 }));
        let second = author.create(json!({ "x": 2 }));

        assert_eq!(first.author(), author.node_id());
        assert_eq!(first.seq(), 1);
        assert_eq!(second.seq(), 2);
        assert_eq!(first.payload(), &json!({ "x": 1 }));
        first.verify_id().unwrap();
        second.verify_id().unwrap();
    }
}
