//! `grep` tool — new architecture (`Tool` trait).
//!
//! Wraps ripgrep to search file contents. Reads `Cwd` from Resources and
//! truncation settings from its own `Params<GrepParams>`.
//!
//! The ripgrep binary resolution logic (`rg_path()`) is shared with the
//! old implementation via `implementations::grep::ripgrep`.

use std::sync::{Arc, LazyLock};
use std::time::Duration;

use crate::DEFAULT_TOOL_OUTPUT_BYTES;
use crate::computer::content_search::RootKind;
use crate::implementations::grok_build::grep::capped_output::{CappedOutput, Fill};
use crate::implementations::grok_build::grep::card::{
