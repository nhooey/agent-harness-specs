use crate::implementations::grok_build::task::backend::SubagentBackendResource;
use crate::implementations::grok_build::task::types::{
    ActiveAgentMessageOperation, ActiveAgentMessageOutcome, ActiveAgentMessageQuotaKind,
    ActiveAgentMessageRequest, ActiveMessageTarget, AgentMessageSenderResource,
    SubagentDepthCounter,
};
use crate::types::tool::{ToolKind, ToolNamespace};

pub const SEND_SUBAGENT_MESSAGE_TOOL_NAME: &str = "send_subagent_message";

/// How the message reaches an active subagent. An inactive subagent always
/// wakes and runs the text as its next turn.
#[derive(
    Debug, Clone, Copy, PartialEq, Eq, serde::Serialize, serde::Deserialize, schemars::JsonSchema,
)]
