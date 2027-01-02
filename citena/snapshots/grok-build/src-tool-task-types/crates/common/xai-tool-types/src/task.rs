//! Input/output types for the background-task / sub-agent task tools
//! (`task`, `get_task_output`, `wait_tasks`).

use schemars::JsonSchema;
use serde::{Deserialize, Serialize};

// ───────────────────────────────────────────────────────────────────────────
// `task` (spawn) tool — Input
// ───────────────────────────────────────────────────────────────────────────

/// Input for the `task` tool — launches a subagent to handle a task
/// autonomously.
///
/// Field descriptions name parameters literally: prod chat derives its
/// model-facing `arguments_schema` from this type with no template renderer.
