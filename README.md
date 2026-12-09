# locap2p

Trust-based locality-aware framework for distributed applications.

## Network architecture

```mermaid
flowchart LR
	subgraph Server
		A[bootstrap]
		B[relay]
	end
	
	C[node]
	D[node]
	E[node]
	F[node]
	G[node]

	C <--> A
	C <--> B
	C <--> D
	C --> E		
	D <--> E
	E <--> G
	F <--> G
```

## Framework / application architecture
```mermaid
flowchart TD
	subgraph Rust application process
		A[Application code]
		B[locap2p-host]
	end
	
	subgraph Other application process
		C[Application code]
		D[locap2p-ipc-host]
		E[locap2p-host]
	end
	
	F[locap2p-gossip]
	G[locap2p-network]
	
	A <--> B
	B <--> F
	C <--> D
	D <--> E
	E <--> F
	F <--> G
```

Rust applications link `locap2p-host` and call it directly. Applications in other
languages use `locap2p-ipc-host`, which exposes the same host over newline-delimited
JSON on a Unix socket. Both paths use the same gossip and networking layers.

## Dependencies

If using NixOS, simply run:
```sh
nix develop
```

Otherwise, read the ```flake.nix``` file to install required dependencies.

## Running bootstrap and relay

The bootstrap and relay services can either be ran locally on a machine, or remotely on a virtual private server (VPS).

Both the bootstrap and relay services have been dockerised for deployment. Therefore, they can be executed either by Cargo or Docker.

Each service prints the endpoint to put into the application configuration.

### Configuration

Services need configuration files set-up. Examples can be found:
```
config/services/bootstrap.example.toml
config/services/relay.example.toml
```

Use these examples to populate the profile-specific files:
```
config/services/bootstrap.local.toml
config/services/bootstrap.remote.toml
config/services/relay.local.toml
config/services/relay.remote.toml
```

### Cargo
```sh
cargo run -p locap2p-bootstrap -- --config config/services/bootstrap.local.toml
cargo run -p locap2p-relay -- --config config/services/relay.local.toml

cargo run -p locap2p-bootstrap -- --config config/services/bootstrap.remote.toml
cargo run -p locap2p-relay -- --config config/services/relay.remote.toml
```

### Docker

To deploy locally:

```sh
./deploy/scripts/local-up.sh
./deploy/scripts/local-down.sh
```

To spin up and teardown a VPS:
```sh
./deploy/scripts/vps-up.sh
./deploy/scripts/vps-down.sh
```

To deploy to a remote VPS:
```sh
./deploy/scripts/remote-up.sh
./deploy/scripts/remote-down.sh
```

To monitor the logs:
```sh
docker logs -f locap2p-bootstrap-1
docker logs -f locap2p-relay-1
```

#### Virtual Private Servers

This project uses DigitalOcean Droplets. But this is just an option.

1. Create a DigitalOcean account and add billing.
2. Create a Personal Access Token with read/write access.
3. Add your SSH public key under **Settings -> Security -> SSH Keys**.
4. Authenticate `doctl`, using the Personal Access Token:

```sh
doctl auth init
doctl compute ssh-key list
```

Need to populate the `deploy/.env` file. Use the `deploy/.env.example` file as reference. Put the SSH key fingerprint in `deploy/.env` as `DO_SSH_KEY`.

## Running the demo applications

Application configuration examples live in `config/applications/`. Copy an example to a local or remote file and fill in the endpoints printed by the bootstrap and relay services.

```
config/applications/java-demo.example.json
config/applications/rust-demo.example.json
```

Copy these over and configure them appropriately:
```
config/applications/java-demo.local.json
config/applications/java-demo.remote.json
config/applications/rust-demo.local.json
config/applications/rust-demo.remote.json
```

### Java demo (via IPC)

```sh
cargo build -p locap2p-ipc-host

./apps/locap2p-java-demo/gradlew -p apps/locap2p-java-demo :app:run --args="--host-bin $PWD/target/debug/locap2p-ipc-host --config $PWD/config/applications/java-demo.local.json"

./apps/locap2p-java-demo/gradlew -p apps/locap2p-java-demo :app:run --args="--host-bin $PWD/target/debug/locap2p-ipc-host --config $PWD/config/applications/java-demo.local.json --headless --random"

./apps/locap2p-java-demo/gradlew -p apps/locap2p-java-demo :app:run --args="--host-bin $PWD/target/debug/locap2p-ipc-host --config $PWD/config/applications/java-demo.remote.json"
```

### Rust demo (direct host)

```sh
cargo run -p locap2p-rust-demo -- --config config/applications/rust-demo.local.json

cargo run -p locap2p-rust-demo -- --config config/applications/rust-demo.remote.json
```

## Useful resources

### JIRA

https://jameskeywood.atlassian.net/jira/software/projects/LOC/summary

### NixOS
- Rust Rover: https://nixos.wiki/wiki/Rust_Rover
- Rust overlay: https://github.com/oxalica/rust-overlay

### Build tools
- Cargo: https://docs.rs/cargo/latest/cargo/
  - Workspaces: https://doc.rust-lang.org/cargo/reference/workspaces.html
- Gradle: https://docs.gradle.org/
- Checkstyle plugin: https://checkstyle.org/getting-started.html

### Deployment tools
- Docker: https://docs.docker.com/
  - Build: https://docs.docker.com/build/
  - Context (dockerignore): https://docs.docker.com/build/concepts/context/
  - Compose: https://docs.docker.com/compose/
- GitHub packaging: https://docs.github.com/en/packages/working-with-a-github-packages-registry/working-with-the-container-registry
- DigitalOcean droplets: https://cloud.digitalocean.com/droplets

### Programming
- Rust book: https://doc.rust-lang.org/book/
- Rust Design Patterns: https://rust-unofficial.github.io/patterns/
- CLI args with Rust: https://rust-cli.github.io/book/tutorial/cli-args.html

### Networking
- libp2p docs: https://libp2p.io/docs/
	- AutoNAT: https://libp2p.io/docs/autonat/
	- Circuit Relay: https://libp2p.io/docs/circuit-relay/
	- Hole Punching: https://libp2p.io/docs/hole-punching/
	- DCUtR: https://libp2p.io/docs/dcutr/
- Rust libp2p: https://github.com/libp2p/rust-libp2p
- Listen vs. Advertised addresses: https://www.linkedin.com/pulse/listen-addresses-advertised-exploring-benefits-use-cases-amr-amin/
- NAT Hairpinning: https://oneuptime.com/blog/post/2026-03-20-nat-hairpinning-loopback/view

### IPC
- Overview: https://en.wikipedia.org/wiki/Inter-process_communication
- STDIN/STDOUT/STDERR: https://stackoverflow.com/questions/3385201/confused-about-stdin-stdout-and-stderr
- NDJSON: https://en.wikipedia.org/wiki/JSON_streaming
- Unix Domain Sockets: https://kernel-internals.org/ipc/unix-sockets/
- Rust Tokio UnixStream: https://docs.rs/tokio/latest/tokio/net/struct.UnixStream.html
- Java Unix Domain Sockets: https://inside.java/2021/02/03/jep380-unix-domain-sockets-channels/
