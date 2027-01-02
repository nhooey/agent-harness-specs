use codex_protocol::openai_models::ToolMessage;
use codex_tools::JsonSchema;
use codex_tools::ResponsesApiNamespace;
use codex_tools::ResponsesApiNamespaceTool;
use codex_tools::ResponsesApiTool;
use codex_tools::ToolName;
use codex_tools::ToolSpec;
use codex_tools::with_catalog_tool_message;
use std::collections::BTreeMap;

pub(crate) const MCP_RESOURCE_NAMESPACE: &str = "mcp_utils";
pub(crate) const DEFERRED_MCP_RESOURCE_TOOLS: &str = "deferred_mcp_resource_tools";
pub(super) const LIST_RESOURCES_TOOL_NAME: &str = "list_mcp_resources";
pub(super) const LIST_RESOURCE_TEMPLATES_TOOL_NAME: &str = "list_mcp_resource_templates";
pub(super) const READ_RESOURCE_TOOL_NAME: &str = "read_mcp_resource";
