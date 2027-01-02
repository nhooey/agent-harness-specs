//! `PromptContext` captures the agent-specific inputs to prompt rendering as a serializable struct.
//! Users can dump it as JSON and inspect individual sections.
//!
//! Rendering is done by `ToolBridge::render_prompt()` which delegates to `TemplateRenderer` in `xai-grok-tools`.
//! This struct does NOT own a render engine; it provides placeholders and discovered sections.
use crate::config::PromptMode;
use crate::prompt::agents_md::{self, AgentConfigFile};
use crate::prompt::template::{apply_patch_template, base_template, subagent_template};
use serde::de;
use serde::{Deserialize, Serialize};
/// Selects which base template to use for `Extend` mode rendering.
///
/// Built-in variants decrypt the template on demand and never store the plaintext persistently, ensuring it is zeroed after use.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Default)]
#[serde(rename_all = "snake_case")]
