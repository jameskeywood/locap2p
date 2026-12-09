//! Minimal distributed messaging demo that uses the in-process host directly.
use std::path::PathBuf;

use anyhow::{Context, Result};
use clap::Parser;
use locap2p_host::{Event, FrameworkConfig, HostEvent, start};
use serde_json::json;
use tokio::io::{AsyncBufReadExt, BufReader};
use tracing_subscriber::EnvFilter;

#[derive(Debug, Parser)]
#[command(name = "locap2p-rust-demo")]
struct Cli {
    /// Path to the framework configuration file.
    #[arg(long)]
    config: PathBuf,
}

#[tokio::main]
async fn main() -> Result<()> {
    init_tracing();

    let cli = Cli::parse();
    let config = load_config(&cli)?;
    let mut host = start(&config)?;
    let mut stdin = BufReader::new(tokio::io::stdin()).lines();

    println!("node: {}", host.node_id());
    println!("Type a message and press Enter. Press Ctrl-C to quit.");

    loop {
        tokio::select! {
            line = stdin.next_line() => {
                match line? {
                    Some(line) if !line.trim().is_empty() => {
                        host.publish(json!({
                            "message": line.trim(),
                        }))
                        .await?;
                    }
                    Some(_) => {}
                    None => break,
                }
            }
            event = host.next_event() => {
                match event {
                    Some(HostEvent::Event(event)) => print_message(&event),
                    Some(HostEvent::PeerJoined(peer)) => println!("peer joined: {peer}"),
                    Some(HostEvent::PeerLeft(peer)) => println!("peer left: {peer}"),
                    None => break,
                }
            }
            _ = tokio::signal::ctrl_c() => break,
        }
    }

    Ok(())
}

fn load_config(cli: &Cli) -> Result<FrameworkConfig> {
    let contents = std::fs::read_to_string(&cli.config)
        .with_context(|| format!("failed to read {}", cli.config.display()))?;
    serde_json::from_str(&contents).context("failed to parse configuration")
}

fn print_message(event: &Event) {
    let message = event
        .payload()
        .get("message")
        .and_then(|value| value.as_str())
        .unwrap_or("<non-text event>");

    println!("{}: {message}", event.author());
}

fn init_tracing() {
    tracing_subscriber::fmt()
        .with_env_filter(
            EnvFilter::try_from_default_env().unwrap_or_else(|_| EnvFilter::new("info")),
        )
        .with_writer(std::io::stderr)
        .init();
}
