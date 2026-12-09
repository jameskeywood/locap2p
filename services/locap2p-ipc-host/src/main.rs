//! Adapts the in-process locap2p host to newline-delimited JSON over a Unix
//! socket.
use std::path::PathBuf;

use anyhow::Result;
use clap::Parser;
use tracing_subscriber::EnvFilter;

mod session;

#[derive(Debug, Parser)]
#[command(name = "locap2p-ipc-host")]
struct Cli {
    /// Path to the Unix socket created by the application.
    #[arg(long)]
    ipc_socket: PathBuf,
}

#[tokio::main]
async fn main() -> Result<()> {
    init_tracing();

    let cli = Cli::parse();
    session::run(cli.ipc_socket).await
}

fn init_tracing() {
    tracing_subscriber::fmt()
        .with_env_filter(
            EnvFilter::try_from_default_env().unwrap_or_else(|_| EnvFilter::new("info")),
        )
        .with_writer(std::io::stderr)
        .init();
}
