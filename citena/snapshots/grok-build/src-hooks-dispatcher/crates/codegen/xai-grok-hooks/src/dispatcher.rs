use tracing::Instrument;

use crate::config::HookSpec;
use crate::discovery::HookRegistry;
use crate::event::{HookEventEnvelope, HookEventName, MAX_HOOK_FEEDBACK_CHARS, clip_text};
use crate::result::{HookDecision, HookRunResult, PromptDecision};
use crate::runner::{self, GateKind, HookRunnerResult, RunContext};
use crate::trust::DisabledHooks;

fn dispatch_span(event: HookEventName, hook_count: usize) -> tracing::Span {
    tracing::info_span!(
        "hooks.dispatch",
        hook_event = %event,
        hook_count = hook_count as i64,
        num_success = tracing::field::Empty,
