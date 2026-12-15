# Gossip

## Overview

The gossip layer delivers application events to peers using:

- **eager push** when an event is published, for low latency;
- **periodic pull**, for repair after loss, disconnection, or late joins.

Gossip also owns session membership. Bootstrap only supplies candidate peers;
membership records establish and expire actual members.

## Implementations

### `AntiEntropyGossip`

The baseline implementation.

- Peer selection is round-robin.
- Pull and push rotate independently through their target sets.
- Locality and trust scores are accepted but do not affect selection.
- Pull contacts up to `fanout` active members and candidates each sync interval.
- Push contacts up to `fanout` active members when a local event is published.

### `LocalityAntiEntropyGossip`

Anti-entropy with locality-weighted peer selection.

- Peer selection is smooth weighted round-robin.
- Weight is `1 + 8 * locality_score`.
- Pull and push maintain independent selection state.
- Locality defaults to `0.5` for unknown peers.
- Trust defaults to `0.0` for unknown peers and is accepted but ignored by
  selection.
- Total pull and push volume is unchanged; locality changes how the fixed
  number of slots is distributed between peers.
- Equal scores reproduce round-robin selection.
- Positive weights guarantee eventual selection. There is no random
  exploration.
- When `fanout` is greater than or equal to the number of eligible peers, all
  peers are selected every round and locality has no effect.

`start` uses `LocalityAntiEntropyGossip`. `AntiEntropyGossip` remains available
by direct construction. Locality storage and score semantics are described in
[locality.md](locality.md). Trust storage and score semantics are described in
[trust.md](trust.md).

## Membership

Each node has a versioned membership record:

```text
PeerRecord {
    peer_id,
    addresses,
    version,
    expires_at_ms,
    state: active | left,
}
```

Records are merged by version. A newer active record adds a member; a newer
`left` record removes it. Peers renew their records periodically. A peer
expires locally after its record lifetime plus the configured grace period.

Membership records are included in every pull, pull response and push.

## Pull

Every sync interval, a node:

1. refreshes its local membership record;
2. builds a `Pull` containing its event digest and membership records;
3. selects peers using its peer selector;
4. sends the same request to each selected peer;
5. merges returned membership records;
6. validates and merges missing events from active members.

A pull only transfers events from the responder to the requester. A node's own
events reach the responder through push, or when the responder pulls from it.

## Push

When an application event is published:

1. gossip integrates it into the local event set;
2. if it is new, gossip emits it to the application;
3. gossip selects active members using its peer selector;
4. gossip sends a `Push` containing the event and membership records.

Receivers merge membership, validate the event, integrate it if the sender is an
active member, and return `PushAck`.

Push is not forwarded on receipt. Distant nodes receive events through pull.
Duplicates received through both push and pull are ignored because the event set
is grow-only.

## Event loop

A single event loop handles queued application notifications, the pull timer,
and network events. All event-set and membership access happens in that loop, so
no locks are required.

## Failure handling

- Failed requests are logged and retried by later pulls.
- Malformed messages are discarded.
- Duplicate events are ignored.
- Offline nodes catch up after reconnecting.
- Membership records expire after their TTL plus grace.
- Failed candidates are removed from the candidate set.

## Configuration

| Setting | Meaning |
|---|---|
| `sync_interval_ms` | Time between pull rounds |
| `fanout` | Peers contacted per pull or push |
| `max_events_per_response` | Maximum events returned by one pull response |
| `membership_ttl_ms` | Membership record lifetime |
| `expiry_grace_ms` | Local tolerance before reporting a member left |
| `event_lifetime_ms` | Event retention lifetime; `null` keeps events indefinitely |
