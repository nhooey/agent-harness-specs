//! Filesystem scanning for plugin directories.
//!
//! Discovers plugins from multiple sources in priority order:
//! 1. CLI `--plugin-dir` paths (scope: `CliOverride`)
//! 2. `.grok/plugins/*/` (scope: `Project`, walked from cwd to worktree root)
//! 3. `.claude/plugins/*/` (scope: `Project`, compat)
//! 4. `~/.grok/plugins/*/` (scope: `User`)
//! 5. `~/.claude/plugins/*/` (scope: `User`, compat)
//!    `~/.grok/installed-plugins/*/` (scope: `User`, marketplace installs)
//!    Installed plugins from `~/.claude/plugins/installed_plugins.json` (scope: `User`)
//! 6. Paths from `[plugins].paths` in config (scope: `ConfigPath`)
//!
//! Deduplicates by canonical path and resolves name conflicts via the canonical source precedence.

use std::collections::{HashMap, HashSet};
