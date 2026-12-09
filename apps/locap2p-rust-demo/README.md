# locap2p Rust demo

A minimal distributed messaging application that links `locap2p-host` directly.
It does not use the IPC host.

Each line typed into stdin is published to the shared gossip session. Received
events are printed as `node_id: message`.

## Run

From the repository root:

```sh
cp config/applications/rust-demo.example.json config/applications/rust-demo.local.json
cargo run -p locap2p-rust-demo -- --config config/applications/rust-demo.local.json
```

The identity key path comes from `identity.path` in the configuration file. The
host loads an existing key or generates one at that path.

## Run two local peers

Each peer needs its own configuration file so that it has a distinct identity
key. Copy the example twice:

```sh
cp config/applications/rust-demo.example.json config/applications/rust-demo.alice.json
cp config/applications/rust-demo.example.json config/applications/rust-demo.bob.json
```

Set `identity.path` in each file to a different key, for example:

```
state/rust-demo/alice/node.key
state/rust-demo/bob/node.key
```

Then start both peers in separate terminals:

```sh
cargo run -p locap2p-rust-demo -- --config config/applications/rust-demo.alice.json
cargo run -p locap2p-rust-demo -- --config config/applications/rust-demo.bob.json
```

Local mDNS discovery may take a few seconds. Press Ctrl-C or Ctrl-D to quit.
