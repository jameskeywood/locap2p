use std::path::PathBuf;

use anyhow::{Context, Result};
use locap2p_host::{HostEvent, start};
use locap2p_ipc::{ApplicationFrame, FrameworkFrame, IpcError, read_frame, write_frame};
use tokio::io::{
    AsyncBufRead, AsyncBufReadExt, AsyncRead, AsyncWrite, AsyncWriteExt, BufReader, Lines,
};
use tokio::net::UnixStream;
use tokio::sync::mpsc;
use tracing::{debug, info, warn};

pub(crate) async fn run(ipc_socket: PathBuf) -> Result<()> {
    let stream = UnixStream::connect(&ipc_socket)
        .await
        .with_context(|| format!("failed to connect to {}", ipc_socket.display()))?;

    serve(stream).await
}

async fn serve<S>(stream: S) -> Result<()>
where
    S: AsyncRead + AsyncWrite + Send + Unpin + 'static,
{
    let (reader, writer) = tokio::io::split(stream);
    let mut lines = BufReader::new(reader).lines();
    let (frames_tx, frames_rx) = mpsc::channel(64);
    let writer_task = tokio::spawn(write_frames(frames_rx, writer));

    let result = session(&mut lines, &frames_tx).await;

    drop(frames_tx);
    let writer_result = writer_task.await.context("IPC writer task failed")?;

    result.and(writer_result)
}

async fn session<R>(lines: &mut Lines<R>, frames: &mpsc::Sender<FrameworkFrame>) -> Result<()>
where
    R: AsyncBufRead + Unpin,
{
    let config = match read_frame::<ApplicationFrame, _>(lines).await {
        Ok(Some(ApplicationFrame::Configure { config })) => config,
        Ok(Some(frame)) => {
            return fail(
                frames,
                format!("expected a configure frame before any other frame, received {frame:?}"),
            )
            .await;
        }
        Ok(None) => return Ok(()),
        Err(error) => return fail(frames, format!("invalid IPC frame: {error}")).await,
    };

    let mut host = match start(&config) {
        Ok(host) => host,
        Err(error) => {
            return fail(frames, format!("failed to start host: {error}")).await;
        }
    };

    if !send(
        frames,
        FrameworkFrame::Ready {
            node_id: host.node_id().clone(),
        },
    )
    .await
    {
        return Ok(());
    }

    info!(
        node_id = %host.node_id(),
        application = %config.application.id,
        session = %config.application.session,
        event_lifetime_ms = ?config.gossip.event_lifetime_ms,
        "host ready"
    );

    loop {
        tokio::select! {
            frame = read_frame::<ApplicationFrame, _>(lines) => {
                match frame {
                    Ok(Some(ApplicationFrame::Locality { node_id, score })) => {
                        debug!(%node_id, score, "updated locality score");
                        host.set_locality(node_id, score);
                    }
                    Ok(Some(ApplicationFrame::Trust { node_id, score })) => {
                        debug!(%node_id, score, "updated trust score");
                        host.set_trust(node_id, score);
                    }
                    Ok(Some(ApplicationFrame::Publish { payload })) => {
                        match host.publish(payload).await {
                            Ok(event) => {
                                info!(
                                    event_id = %event.id(),
                                    author = %event.author(),
                                    "published event"
                                );
                            }
                            Err(error) => {
                                warn!(%error, "failed to publish event");
                                if !send(frames, FrameworkFrame::Error {
                                    message: error.to_string(),
                                })
                                .await
                                {
                                    break;
                                }
                            }
                        }
                    }
                    Ok(Some(ApplicationFrame::Configure { .. })) => {
                        if !send(frames, FrameworkFrame::Error {
                            message: "host is already configured".to_owned(),
                        })
                        .await
                        {
                            break;
                        }
                    }
                    Ok(None) => break,
                    Err(error) => {
                        warn!(%error, "invalid IPC frame");
                        if !send(frames, FrameworkFrame::Error {
                            message: error.to_string(),
                        })
                        .await
                        {
                            break;
                        }
                        if matches!(&error, IpcError::Io(_)) {
                            break;
                        }
                    }
                }
            }
            event = host.next_event() => {
                match event {
                    Some(HostEvent::Event(event)) => {
                        if !send(frames, FrameworkFrame::Event { event }).await {
                            break;
                        }
                    }
                    Some(HostEvent::PeerJoined(node_id)) => {
                        if !send(frames, FrameworkFrame::PeerJoined { node_id }).await {
                            break;
                        }
                    }
                    Some(HostEvent::PeerLeft(node_id)) => {
                        if !send(frames, FrameworkFrame::PeerLeft { node_id }).await {
                            break;
                        }
                    }
                    None => break,
                }
            }
        }
    }

    Ok(())
}

async fn send(frames: &mpsc::Sender<FrameworkFrame>, frame: FrameworkFrame) -> bool {
    frames.send(frame).await.is_ok()
}

async fn fail(frames: &mpsc::Sender<FrameworkFrame>, message: impl Into<String>) -> Result<()> {
    let message = message.into();
    let _ = frames
        .send(FrameworkFrame::Error {
            message: message.clone(),
        })
        .await;

    anyhow::bail!("{message}")
}

async fn write_frames<W>(mut frames: mpsc::Receiver<FrameworkFrame>, mut writer: W) -> Result<()>
where
    W: AsyncWrite + Unpin,
{
    while let Some(frame) = frames.recv().await {
        write_frame(&mut writer, &frame).await?;
    }

    writer.shutdown().await?;
    Ok(())
}

#[cfg(test)]
mod tests {
    use locap2p_host::{FrameworkConfig, NodeId};
    use serde_json::json;
    use tokio::io::{AsyncWrite, AsyncWriteExt};
    use tokio::time::{Duration, timeout};

    use super::*;

    fn config(directory: &tempfile::TempDir) -> FrameworkConfig {
        serde_json::from_value(json!({
            "schema_version": 1,
            "application": {
                "id": "locap2p-test/1",
                "session": "test"
            },
            "identity": {
                "path": directory.path().join("node.key")
            },
            "network": {
                "listen_addrs": [],
                "request_timeout_ms": 1000,
                "enable_mdns": false
            },
            "discovery": {
                "bootstrap": []
            },
            "connectivity": {
                "relay": [],
                "reserve_relay": false,
                "prefer_direct": true,
                "enable_dcutr": false
            },
            "gossip": {
                "sync_interval_ms": 1000,
                "fanout": 3,
                "max_events_per_response": 64,
                "membership_ttl_ms": 10000,
                "expiry_grace_ms": 1000,
                "event_lifetime_ms": null
            }
        }))
        .unwrap()
    }

    async fn write<W>(writer: &mut W, frame: &ApplicationFrame)
    where
        W: AsyncWrite + Unpin,
    {
        write_frame(writer, frame).await.unwrap();
    }

    #[tokio::test]
    async fn configure_then_publish_returns_ready_and_event() {
        let directory = tempfile::tempdir().unwrap();
        let (server, client) = tokio::io::duplex(4096);
        let (reader, mut writer) = tokio::io::split(client);
        let mut lines = BufReader::new(reader).lines();
        let task = tokio::spawn(serve(server));

        write(
            &mut writer,
            &ApplicationFrame::Configure {
                config: config(&directory),
            },
        )
        .await;

        let ready = read_frame::<FrameworkFrame, _>(&mut lines).await.unwrap();
        assert!(matches!(ready, Some(FrameworkFrame::Ready { .. })));

        write(
            &mut writer,
            &ApplicationFrame::Locality {
                node_id: NodeId::from("peer"),
                score: 0.8,
            },
        )
        .await;
        write(
            &mut writer,
            &ApplicationFrame::Trust {
                node_id: NodeId::from("peer"),
                score: -0.4,
            },
        )
        .await;
        write(
            &mut writer,
            &ApplicationFrame::Publish {
                payload: json!({ "message": "hello" }),
            },
        )
        .await;

        let frame = timeout(
            Duration::from_secs(2),
            read_frame::<FrameworkFrame, _>(&mut lines),
        )
        .await
        .unwrap()
        .unwrap();

        match frame {
            Some(FrameworkFrame::Event { event }) => {
                assert_eq!(event.payload(), &json!({ "message": "hello" }));
            }
            other => panic!("expected event frame, got {other:?}"),
        }

        writer.shutdown().await.unwrap();
        task.await.unwrap().unwrap();
    }

    #[tokio::test]
    async fn second_configure_returns_an_error() {
        let directory = tempfile::tempdir().unwrap();
        let (server, client) = tokio::io::duplex(4096);
        let (reader, mut writer) = tokio::io::split(client);
        let mut lines = BufReader::new(reader).lines();
        let task = tokio::spawn(serve(server));

        write(
            &mut writer,
            &ApplicationFrame::Configure {
                config: config(&directory),
            },
        )
        .await;
        let _ = read_frame::<FrameworkFrame, _>(&mut lines).await.unwrap();

        write(
            &mut writer,
            &ApplicationFrame::Configure {
                config: config(&directory),
            },
        )
        .await;

        let frame = timeout(
            Duration::from_secs(2),
            read_frame::<FrameworkFrame, _>(&mut lines),
        )
        .await
        .unwrap()
        .unwrap();

        assert!(matches!(frame, Some(FrameworkFrame::Error { .. })));

        writer.shutdown().await.unwrap();
        task.await.unwrap().unwrap();
    }

    #[tokio::test]
    async fn malformed_first_frame_returns_an_error() {
        let (server, client) = tokio::io::duplex(1024);
        let (reader, mut writer) = tokio::io::split(client);
        let mut lines = BufReader::new(reader).lines();
        let task = tokio::spawn(serve(server));

        writer.write_all(b"not json\n").await.unwrap();

        let frame = timeout(
            Duration::from_secs(2),
            read_frame::<FrameworkFrame, _>(&mut lines),
        )
        .await
        .unwrap()
        .unwrap();

        assert!(matches!(frame, Some(FrameworkFrame::Error { .. })));

        writer.shutdown().await.unwrap();
        assert!(task.await.unwrap().is_err());
    }

    #[tokio::test]
    async fn eof_after_configure_shuts_down_cleanly() {
        let directory = tempfile::tempdir().unwrap();
        let (server, client) = tokio::io::duplex(4096);
        let (reader, mut writer) = tokio::io::split(client);
        let mut lines = BufReader::new(reader).lines();
        let task = tokio::spawn(serve(server));

        write(
            &mut writer,
            &ApplicationFrame::Configure {
                config: config(&directory),
            },
        )
        .await;
        let _ = read_frame::<FrameworkFrame, _>(&mut lines).await.unwrap();

        writer.shutdown().await.unwrap();
        task.await.unwrap().unwrap();
    }
}
