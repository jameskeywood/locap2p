use libp2p::{
    StreamProtocol, identify,
    identity::Keypair,
    mdns, relay, request_response,
    swarm::{NetworkBehaviour, behaviour::toggle::Toggle},
};
use locap2p_config::{ApplicationId, SessionId};

use crate::error::NetworkError;

/// Versioned application protocol used for anti-entropy exchanges.
pub(crate) fn session_protocol(
    application: &ApplicationId,
    session: &SessionId,
) -> Result<StreamProtocol, NetworkError> {
    let mut hasher = blake3::Hasher::new();
    hasher.update(application.as_str().as_bytes());
    hasher.update(&[0]);
    hasher.update(session.as_str().as_bytes());
    let hash = hasher.finalize().to_hex();

    StreamProtocol::try_from_owned(format!("/locap2p/{hash}/sync/1"))
        .map_err(|error| NetworkError::Config(format!("invalid synchronization protocol: {error}")))
}

#[derive(NetworkBehaviour)]
pub(crate) struct Behaviour {
    pub(crate) sync: request_response::cbor::Behaviour<Vec<u8>, Vec<u8>>,
    pub(crate) seeds: locap2p_discovery::Behaviour,
    pub(crate) connectivity: locap2p_connectivity::Behaviour,
    pub(crate) identify: identify::Behaviour,
    pub(crate) mdns: Toggle<mdns::tokio::Behaviour>,
}

impl Behaviour {
    pub(crate) fn new(
        key: &Keypair,
        sync_protocol: StreamProtocol,
        request_timeout: std::time::Duration,
        enable_dcutr: bool,
        enable_mdns: bool,
        relay_client: relay::client::Behaviour,
    ) -> Result<Self, Box<dyn std::error::Error + Send + Sync>> {
        let request_config =
            request_response::Config::default().with_request_timeout(request_timeout);

        let sync = request_response::cbor::Behaviour::<Vec<u8>, Vec<u8>>::new(
            [(sync_protocol, request_response::ProtocolSupport::Full)],
            request_config,
        );

        let identify = identify::Behaviour::new(identify::Config::new(
            "/locap2p/identify/1".to_owned(),
            key.public(),
        ));

        let mdns: Toggle<mdns::tokio::Behaviour> = enable_mdns
            .then(|| {
                mdns::tokio::Behaviour::new(mdns::Config::default(), key.public().to_peer_id())
            })
            .transpose()?
            .into();

        Ok(Self {
            sync,
            seeds: locap2p_discovery::Behaviour::client(request_timeout),
            connectivity: locap2p_connectivity::Behaviour::new(key, relay_client, enable_dcutr),
            identify,
            mdns,
        })
    }
}
