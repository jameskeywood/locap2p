# Rust host API

Rust applications use `locap2p-host` directly. The host owns network and gossip
startup, authors events, and exposes an event stream. No IPC process or socket is
involved.

Applications in other languages should use the [IPC host](ipc.md) instead.

## Example

```rust
use locap2p_host::{FrameworkConfig, HostEvent, start};
use tokio::io::{AsyncBufReadExt, BufReader};

let config: FrameworkConfig = serde_json::from_str(&std::fs::read_to_string(path)?)?;
let mut host = start(&config)?;
let mut stdin = BufReader::new(tokio::io::stdin()).lines();

loop {
    tokio::select! {
        line = stdin.next_line() => {
            if let Some(line) = line? {
                host.publish(serde_json::json!({ "message": line })).await?;
            }
        }
        event = host.next_event() => match event {
            Some(HostEvent::Event(event)) => println!("{}: {}", event.author(), event.payload()),
            Some(HostEvent::PeerJoined(peer)) => println!("joined: {peer}"),
            Some(HostEvent::PeerLeft(peer)) => println!("left: {peer}"),
            None => break,
        }
    }
}
```

The complete runnable example is
[`apps/locap2p-rust-demo`](../apps/locap2p-rust-demo).

## API

| Method | Purpose |
|---|---|
| `start(&FrameworkConfig)` | Starts networking and gossip and returns a ready host |
| `host.node_id()` | Returns the local peer identity |
| `host.publish(payload).await` | Authors, locally integrates, and publishes an event |
| `host.next_event().await` | Waits for the next event, peer join, or peer leave |
| `host.set_locality(node_id, score)` | Supplies an application-defined peer locality score |
| `host.set_trust(node_id, score)` | Supplies an application-defined peer trust score |

`publish` returns the authored event after local integration. It is not a
delivery acknowledgement; remote events arrive through `next_event`.

## Runtime and lifecycle

- Drive the host from a Tokio runtime. Gossip uses Tokio timers internally.
- The host is `Send`, so it can be moved into an application task.
- Dropping the host stops the node. There is no separate shutdown call.
- The library never initializes tracing. The application owns its subscriber.

## Configuration

The application loads a `FrameworkConfig` and passes it to `start`. Configuration
examples live in `config/applications/`; see [configuration.md](configuration.md).
