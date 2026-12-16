# IPC host

## Overview

`locap2p-ipc-host` exposes the in-process host to applications written in
languages other than Rust. Rust applications should link `locap2p-host`
directly instead; see [host.md](host.md).

The application and IPC host run as separate processes and communicate over a
Unix domain socket (`AF_UNIX`, `SOCK_STREAM`).

The application is the listener. It creates a private temporary directory,
binds `<directory>/ipc.sock`, starts `locap2p-ipc-host` with
`--ipc-socket <path>`, and accepts one connection from it. The socket and
directory are removed when the application closes the connection.

stdout and stderr are not part of the protocol. The IPC host writes logs to
stderr.

## Framing

Each frame is one UTF-8 JSON object followed by a newline (NDJSON). The IPC host
flushes after every frame, skips empty input lines, and rejects frames larger
than 64 KiB.

## Startup

1. The application loads its configuration file.
2. The application creates and binds the Unix socket.
3. The application starts `locap2p-ipc-host` with `--ipc-socket <path>`.
4. The IPC host connects to the socket.
5. The application sends a configure frame as the first frame.
6. The IPC host starts the network, seed discovery, relay connectivity, and
   gossip through `locap2p-host`.
7. The IPC host writes a ready frame.
8. The application waits for the ready frame before sending publish frames.

`ready` means the configuration was accepted and local networking started. It
does not mean that the bootstrap gateway has been reached, that a seed has been
returned, or that peers have joined.

```json
{"type":"ready","node_id":"12D3KooW..."}
```

## Application to host

| Frame | Fields | Meaning |
|---|---|---|
| configure | config | Supply the application configuration; must be the first frame |
| publish | payload | Ask the IPC host to create and publish an event |
| locality | node_id, score | Supply a peer's locality score |
| trust | node_id, score | Supply a peer's trust score |

Configure frame:

```json
{"type":"configure","config":{"schema_version":1,"application":{...}}}
```

The full configuration schema is described in
[configuration.md](configuration.md).

```json
{"type":"publish","payload":{"x":1,"y":2}}
```

The payload is application-defined JSON. The IPC host adds the event metadata:
author, sequence number, timestamp, and content-addressed identifier.

```json
{"type":"locality","node_id":"12D3KooW...","score":0.82}
```

Applications should supply locality values in `[0, 1]`. The framework stores
the score as supplied and does not validate or clamp it.

```json
{"type":"trust","node_id":"12D3KooW...","score":-0.4}
```

Applications should supply trust values in `[-1, 1]`. The framework stores the
score as supplied and does not validate or clamp it. Trust values are currently
stored but do not affect gossip selection; see [trust.md](trust.md).

## Host to application

| Frame | Fields | Meaning |
|---|---|---|
| ready | node_id | Host is ready; identifies the local node |
| event | event | A newly integrated local or remote event |
| peer_joined | node_id | A peer was discovered |
| peer_left | node_id | A peer expired from discovery |
| error | message | A publish or input frame failed |

Event frame:

```json
{
  "type": "event",
  "event": {
    "id": "7f...",
    "author": "12D3KooW...",
    "seq": 1,
    "timestamp_nanos": 1760000000000000000,
    "payload": {"x":1,"y":2}
  }
}
```

## Delivery semantics

- Publishing has no direct response. The IPC host integrates the event into
  gossip, and the application receives it later as an event frame.
- Local and remote events use the same event frame. The application does not
  need a separate path for its own updates.
- Events are emitted only when newly integrated, so duplicates from push and
  pull are suppressed.
- A configuration that cannot start the host, or a non-configure first frame,
  produces an error frame and the IPC host exits.
- Invalid input after configuration produces an error frame; the IPC host then
  continues reading unless the socket itself failed.
- A second configure frame is rejected because the host is already configured.
- Shutting down the application's write side closes the connection; the IPC host
  sees EOF and exits.

Peer discovery and the meaning of the peer-joined and peer-left frames are
described in [discovery.md](discovery.md). Direct and relayed connectivity is
described in [connectivity.md](connectivity.md).
