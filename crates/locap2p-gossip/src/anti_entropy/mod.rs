//! Anti-entropy gossip implementations and their shared mechanism.

mod baseline;
mod codec;
mod engine;
mod locality;
mod message;

pub use baseline::AntiEntropyGossip;
pub use locality::LocalityAntiEntropyGossip;
