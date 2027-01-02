//! Rendering helpers for [`CompactionStateContext`] that depend on shell-specific types (`xai_grok_tools::MemoryBackend`, memory context).
//!
//! The core [`CompactionStateContext`] struct and its builder live in `xai_chat_state::compaction_utils`.
//! This module adds system-reminder rendering that requires dependencies not available in `xai-chat-state`.
//!
//! The **common** active-agent section (Running Background Tasks: commands, loops, workflows, subagents) plus TODO is formatted by [`xai_grok_compaction::reminder`].
//! That keeps grok-chat and grok-build in lockstep.
//! Harness-only sections (edited files, AGENTS.md, skills, catalog workflows, MCP, memory) stay here.

use std::path::PathBuf;

pub use xai_chat_state::compaction_utils::{
    BackgroundTaskSummary, CompactionInputs, CompactionServerSummary, CompactionStateContext,
    RunningSubagentSummary, ScheduledLoopSummary, TodoSummary, TodoSummaryStatus,
    WorkflowRunSummary, extract_last_user_query, extract_messages_since_last_user,
