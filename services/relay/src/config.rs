use std::{fs, path::PathBuf, time::Duration};

use serde::Deserialize;

/// Static configuration for a relay service.
#[derive(Debug, Clone, Deserialize)]
pub struct RelayConfig {
    /// Addresses the relay listens on.
    pub listen_addrs: Vec<String>,
    /// Persistent identity key used to derive the relay peer ID.
    pub identity_path: PathBuf,
    /// Addresses advertised to the swarm as external addresses.
    pub advertise_addrs: Vec<String>,
    /// Maximum number of active reservations.
    pub max_reservations: usize,
    /// Maximum active reservations per peer.
    pub max_reservations_per_peer: usize,
    /// Maximum number of active circuits.
    pub max_circuits: usize,
    /// Maximum active circuits per peer.
    pub max_circuits_per_peer: usize,
    /// Maximum lifetime of a circuit.
    pub max_circuit_duration_ms: u64,
    /// Maximum bytes transferred over a circuit.
    pub max_circuit_bytes: u64,
}

impl RelayConfig {
    pub fn load(path: impl AsRef<std::path::Path>) -> anyhow::Result<Self> {
        let contents = fs::read_to_string(path)?;
        let config: Self = toml::from_str(&contents)?;
        Ok(config)
    }

    pub fn max_circuit_duration(&self) -> Duration {
        Duration::from_millis(self.max_circuit_duration_ms)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_top_level_limits() {
        let config: RelayConfig = toml::from_str(
            r#"
listen_addrs = ["/ip4/127.0.0.1/tcp/4001"]
advertise_addrs = []
identity_path = "relay.key"
max_reservations = 1
max_reservations_per_peer = 2
max_circuits = 3
max_circuits_per_peer = 4
max_circuit_duration_ms = 5
max_circuit_bytes = 6
"#,
        )
        .unwrap();

        assert_eq!(config.max_reservations, 1);
        assert_eq!(config.max_reservations_per_peer, 2);
        assert_eq!(config.max_circuits, 3);
        assert_eq!(config.max_circuits_per_peer, 4);
        assert_eq!(config.max_circuit_duration_ms, 5);
        assert_eq!(config.max_circuit_bytes, 6);
    }
}
