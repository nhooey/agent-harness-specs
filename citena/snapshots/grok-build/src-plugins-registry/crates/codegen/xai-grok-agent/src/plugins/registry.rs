//! The `PluginRegistry` is the single source of truth for which plugins are loaded in a session.
//! It is built once during `MvpAgent` initialization and can be rebuilt via `/plugins reload`.
//! Each session receives a snapshot.

use std::collections::HashMap;
use std::path::{Path, PathBuf};

use super::discovery::{DiscoveredPlugin, PluginId, PluginOrigin, PluginScope};

/// A loaded plugin with resolved components, ready for use by the session.
#[derive(Debug, Clone)]
pub struct LoadedPlugin {
    /// User-facing plugin name (from manifest or directory name).
    pub name: String,
    /// Stable internal identity.
