use codex_protocol::config_types::ModeKind;
use codex_protocol::request_user_input::RequestUserInputQuestion;
use codex_tools::JsonSchema;
use codex_tools::ResponsesApiNamespace;
use codex_tools::ResponsesApiNamespaceTool;
use codex_tools::ResponsesApiTool;
use codex_tools::ToolName;
use codex_tools::ToolSpec;
use serde::Deserialize;
use std::collections::BTreeMap;

pub(crate) const MESSAGE_USER_NAMESPACE: &str = "message_user";
pub const REQUEST_USER_INPUT_TOOL_NAME: &str = "request_user_input";
pub(crate) const REQUEST_USER_INPUT_ASYNC_TOOL_NAME: &str = "request_user_input_async";
pub(crate) const SEND_MESSAGE_TO_USER_ASYNC_TOOL_NAME: &str = "send_message_to_user_async";
