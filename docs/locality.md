# Locality

Locality is an application-defined relevance score between two nodes.

- Values are expected in `[0, 1]`.
- `0` means no interest.
- `1` means high interest.
- Unknown peers default to `0.5`.
- Locality is local to the observing node and is not replicated.
- The framework treats application-provided values as authoritative and does
  not validate them.
- Scores are removed when a peer leaves.

Scores are stored in the framework's `locap2p-scores` crate. Applications
update them with the IPC `locality` frame described in [ipc.md](ipc.md). Trust
uses the same storage crate; see [trust.md](trust.md).

`LocalityAntiEntropyGossip` maps a score to a peer-selection weight:

```text
weight(score) = 1 + 8 * score
```

The resulting weights are used by smooth weighted round-robin selection. See
[gossip.md](gossip.md).
