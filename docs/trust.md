# Trust

Trust is an application-defined score between two nodes.

- Values are expected in `[-1, 1]`.
- `-1` means no trust.
- `0` means neutral trust.
- `1` means high trust.
- Unknown peers default to `0`.
- Trust is local to the observing node and is not replicated.
- The framework treats application-provided values as authoritative and does
  not validate them.
- Scores are removed when a peer leaves.

Scores are stored alongside locality in the framework's `locap2p-scores` crate.
Applications update them with the IPC `trust` frame described in
[ipc.md](ipc.md).

Trust is stored but not yet used by peer selection. Locality continues to drive
`LocalityAntiEntropyGossip` weights; see [locality.md](locality.md) and
[gossip.md](gossip.md).

The demo application currently assigns every peer the neutral score. Trust
evaluation is application-defined and is expected to evolve independently of
locality evaluation.
