use std::collections::HashMap;
use std::path::{Path, PathBuf};

use serde::{Deserialize, Serialize};
pub use xai_grok_config::ClaudeImport;
use xai_grok_config::compat::CompatHooks;
use xai_grok_config::resolve_global_hook_sources;

use crate::config::{self, HookSpec};
use crate::error::HookError;
use crate::event::HookEventName;
use crate::matcher::HookMatcher;
use crate::trust::Trust;

/// The loaded set of hooks, indexed by event type for fast lookup.
