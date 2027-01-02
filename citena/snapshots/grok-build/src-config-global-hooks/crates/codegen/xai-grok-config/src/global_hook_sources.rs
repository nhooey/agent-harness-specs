//! Grok-owned direct global hook paths shared by shell discovery and sandbox write-deny.
//! These are `$GROK_HOME/hooks`, `hooks-paths`, and absolute registry targets.
//! Relative registry lines, project hooks, and vendor compat are out of scope.

use std::io;
use std::path::{Path, PathBuf};

use crate::loader::{
    MANAGED_CONFIG_FILENAME, REQUIREMENTS_FILENAME, SANDBOX_CONFIG_FILENAME,
    TRUSTED_FOLDERS_FILENAME, USER_CONFIG_FILENAME,
};

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum GlobalHookSourceKind {
    /// `$GROK_HOME/hooks/` (discovered and protected).
