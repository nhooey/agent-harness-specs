//! Records startup AGENTS.md paths for a session.
//!
//! `seed` stores the cwd-to-git-root files discovered at agent build.
//! `check_path` can walk from a later file toward the git root and return
//! nested instruction files that were not in that set. No production
//! caller invokes `check_path`. Nested files below cwd reach the model
//! only through `read_file`.

use std::collections::HashSet;
use std::path::{Path, PathBuf};

use ignore::gitignore::Gitignore;

use crate::types::compat::CompatConfig;

