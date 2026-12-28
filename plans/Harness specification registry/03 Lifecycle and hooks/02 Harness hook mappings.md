---
state: implemented
observed-commit: fd64a19
needs:
  - canonical-lifecycle-events
  - citations-and-experiment-ledger
touches:
  - harnesses/claude-code/lifecycle.yaml
  - harnesses/antigravity-cli/lifecycle.yaml
  - harnesses/opencode/lifecycle.yaml
  - harnesses/codex/lifecycle.yaml
---

# Harness hook mappings

## Observed state

Verified hook mappings for Claude Code, Antigravity CLI, and OpenCode exist only as Markdown tables and bullet notes in [`docs/research/harnesses/lifecycle-events-and-hooks.md`](../../../docs/research/harnesses/lifecycle-events-and-hooks.md), with no verified hook audit for OpenAI Codex.
No per-harness YAML lifecycle specifications exist.

## Desired state

- `harnesses/claude-code/lifecycle.yaml` captures:
  - Execution model: `settings.json` configuration, five handler types (`command`, `http`, `mcp_tool`, `prompt`, `agent`), stdin/stdout JSON plus exit code `2` blocking, `config_shape`, regex/tool-name `matcher_syntax`, `timeout_defaults`, `hook_env_vars` (`CLAUDE_PLUGIN_ROOT`, `CLAUDE_PLUGIN_DATA`), and `multi_hook_semantics`.
  - Complete mapping for every canonical event including per-event `input_paths` (`tool_name`/`tool_input`) and `decision_encodings` (such as `Stop` `decision: "block"`), preserving `verification_status: unverified` on `PostModelSwitch` and `TaskCompleted` blocking.
  - Declared traits (`trait:stop_veto`, `trait:compaction_guard`, `trait:permission_intercept`, `trait:governance_lifecycle`, `trait:post_tool_read_modify_write`).
- `harnesses/antigravity-cli/lifecycle.yaml` captures:
  - Execution model: `hooks.json` configuration (`flat` for `SessionStart`/`Stop`, `grouped` for `PreToolUse`/`PostToolUse`), synchronous `type: "command"` only, strict camelCase protojson, `matcher_syntax`, `timeout_defaults`, `hook_env_vars` (`PLUGIN_ROOT`, `PLUGIN_DATA`), `multi_hook_semantics`, and fail-open for user/workspace hooks vs. fail-closed for org/sandbox/SDK hooks.
  - Complete mapping for every canonical event including per-event `input_paths` (nested `toolCall.name`/`toolCall.args`), `decision_encodings` (`Stop` inverted `decision: "continue"`, `PostInvocation` `terminationBehavior` `force_continue`/`terminate`), `PostToolUse` blind `overwriteResult` (`mutate_output_blind` without `mutate_output_rmw`), `PreToolUse` `force_ask` and `permissionOverrides`, `PreInvocation` `invocationNum == 0` for `prompt.before_submit`, and explicit `unsupported` gaps for compaction, file-watcher, slash-command, task, and session-end hooks.
  - Declared traits (`trait:stop_veto`, `trait:per_llm_call_transform`).
- `harnesses/opencode/lifecycle.yaml` captures:
  - Execution model: in-process JS/TS `@opencode/plugin` Promise and Effect V2 APIs (`config_shape: code_export`), `throw`-to-block and in-place `output` mutation on hooks, observe-only `event` bus subscribers, `timeout_defaults`, and `multi_hook_semantics`.
  - Complete mapping for every canonical event across V1/V2 hooks and events (`tool.execute.before`/`after`, `permission.ask`, `experimental.session.compacting` / `ctx.session.hook("compaction")`, `shell.env`, `tool.definition`, `chat.params`, `chat.headers`, streaming/TUI observers) with `stability` annotations for V1 vs. V2 surfaces, preserving `verification_status: unverified` on `config`/`auth` hook signatures and explicit `unsupported` gap for synchronous stop-veto.
  - Declared traits (`trait:compaction_guard`, `trait:permission_intercept`, `trait:per_llm_call_transform`, `trait:runtime_shaping`, `trait:post_tool_read_modify_write`).
- `harnesses/codex/lifecycle.yaml` captures OpenAI Codex's hook configuration surface, wire protocol, trust boundary (`--dangerously-bypass-hook-trust`), `stability`/`feature_flag` qualifiers, per-event `input_paths` and `decision_encodings`, and explicit `unsupported`/`unverified` entries verified from official docs and local `codex` CLI inspection.
- Every `verified` or `partial` hook mapping carries claim-level `citations[]` pointing to repo-root `sources.yaml` (`git_span`, `web_doc`, or `local_cli` — zero dangling `experiments/` references); `unsupported` entries permit optional citations; `unverified` entries carry zero citations.

## Transition

- Author `harnesses/{claude-code,antigravity-cli,opencode,codex}/lifecycle.yaml` from [`docs/research/harnesses/lifecycle-events-and-hooks.md`](../../../docs/research/harnesses/lifecycle-events-and-hooks.md), official docs (including `agy-customizations/docs/hooks.md`), local `codex` inspection, and `speakeasy-api/agenthooks` provider quirks.
- Verify every canonical event ID in `canonical/lifecycle.yaml` has an explicit mapping or `unsupported`/`unverified` entry in all four files.
- Validate all four files offline against `schemas/harness/lifecycle.schema.json` using `check-jsonschema`, `yamllint`, and `scripts/validate-registry.sh`.
