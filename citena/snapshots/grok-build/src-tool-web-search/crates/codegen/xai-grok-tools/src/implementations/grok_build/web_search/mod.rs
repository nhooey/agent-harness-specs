//! `web_search` tool — new architecture (`Tool` trait).
//!
//! Calls the Responses API with web search capability. Reads the
//! pre-constructed `WebSearchClient` from Resources (inserted by
//! `with_backend()` when the config is `Enabled`).

use crate::implementations::web_search::client::WebSearchClient;
use crate::types::output::WebSearchOutput;
use crate::types::requirements::{Expr, ToolRequirement};
use crate::types::tool::{ToolKind, ToolNamespace};

// ───────────────────────────────────────────────────────────────────────────
// Input
// ───────────────────────────────────────────────────────────────────────────

