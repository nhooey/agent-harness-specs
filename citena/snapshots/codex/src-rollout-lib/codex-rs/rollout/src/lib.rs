//! Rollout persistence and discovery for Codex session files.

use std::sync::LazyLock;

use codex_protocol::protocol::SessionSource;
use serde::de::Error as _;
use serde_json::Value;

pub(crate) mod compression;
pub(crate) mod config;
mod images;
pub(crate) mod list;
mod maintenance;
pub(crate) mod metadata;
mod model_context;
