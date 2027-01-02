use agent_client_protocol as acp;
use xai_grok_tools::types::TaskSnapshot;

use crate::session::feedback::FeedbackRequest as FeedbackRequestData;

pub use crate::extensions::background_task::{BackgroundTaskRow, BackgroundTaskStatus};
pub use crate::session::goal_tracker::GoalClassifierVerdict;

/// Retained for wire backwards compatibility; always empty in the simplified goal model (no deliverables).
#[derive(Debug, Clone, PartialEq, serde::Serialize, serde::Deserialize)]
pub struct GoalDeliverableInfo {
    pub id: u32,
    pub title: String,
    pub status: String,
}
