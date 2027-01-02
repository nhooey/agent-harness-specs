use super::ENVIRONMENT_ID_DESCRIPTION;
use super::LEGACY_ENVIRONMENT_ID_DESCRIPTION;
use super::unified_exec::ExecCommandHandlerOptions;
use codex_tools::JsonSchema;
use codex_tools::ResponsesApiNamespace;
use codex_tools::ResponsesApiNamespaceTool;
use codex_tools::ResponsesApiTool;
use codex_tools::ToolSpec;
use serde_json::Value;
use serde_json::json;
use std::collections::BTreeMap;

pub(super) enum ShellToolContext {
    Direct,
    CodeMode,
