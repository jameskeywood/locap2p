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

The demo application uses a simple Beta reputation model. Each peer has two
running pseudo-counts:

- `r` — good observations;
- `s` — bad observations.

The score is:

```text
rep(r, s) = (r - s) / (r + s + 2)
```

The `+ 2` acts as two neutral prior observations, so a new peer starts at `0`.
The `r` and `s` counts are application state and are not sent over IPC; only
the derived score is.

The demo evaluates trust only when a peer moves. A movement that advances the
peer's sequence number by one and moves exactly one cell is rewarded. A movement
that is impossible for the number of sequence steps elapsed is penalised. First
observations, sequence gaps, stale events, and stationary updates are treated as
unobservable, so peers are not punished for lost or delayed messages. Speed
checks are not implemented yet.
