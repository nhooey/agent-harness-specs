---
state: implemented
observed-commit: fd64a19
needs:
  - canonical-observability-and-transcripts
  - citations-and-experiment-ledger
touches:
  - harnesses/claude-code/observability.yaml
  - harnesses/antigravity-cli/observability.yaml
  - harnesses/opencode/observability.yaml
  - harnesses/codex/observability.yaml
---

# Harness observability mappings

## Observed state

Verified live telemetry options, on-disk storage paths, persisted elements, compaction markers, and live-capture gap matrices for Claude Code, Antigravity CLI, and OpenCode live in [`docs/research/harnesses/observability-and-transcripts.md`](../../../docs/research/harnesses/observability-and-transcripts.md), with no verified observability spec for OpenAI Codex.
No per-harness YAML observability files exist.

## Desired state

- `harnesses/claude-code/observability.yaml` specifies:
  - Live telemetry: full OTLP metrics/logs/beta traces (`CLAUDE_CODE_ENABLE_TELEMETRY=1`, `OTEL_LOGS_EXPORTER`, `OTEL_LOG_TOOL_DETAILS=1`), named events (`claude_code.skill_activated`, `claude_code.compaction`), native `statusLine` JSON hook, and `OSC 9;4` progress status.
  - On-disk transcripts: `$HOME/.claude/projects/<encoded-cwd>/<session-id>.jsonl` and `<session-id>/subagents/agent-<agent_id>.jsonl`, `attachment.type: "skill_listing"` (16-hex digests, no paths), `attachment.type: "instructions"`, `Skill` `tool_use` + `isMeta: true`, resolved `/nix/store/` paths for plugins vs. symlink paths for personal skills, `system`/`compact_boundary` + `isCompactSummary: true` + `attachment.type: "invoked_skills"` (`explicitly_reinjected`), and recommended `session.start` / `session.instructions_loaded` / `compaction.before` / `compaction.after` live snapshots.
- `harnesses/antigravity-cli/observability.yaml` specifies:
  - Live telemetry: explicit `unsupported` status for documented local OTLP export, plus `--log-file` CLI log path and `OSC 9;4` status.
  - On-disk transcripts: `$HOME/.gemini/antigravity-cli/brain/<conversation-id>/.system_generated/logs/transcript.jsonl` (truncated) and `transcript_full.jsonl` (verbatim), internal SQLite DB marked `verification_status: unverified`, explicit `omitted` status for `<skills>` catalog and `<user_rules>`, inferred `read_file` (`*/SKILL.md`) / `<SKILL>` block detection, `rootConversationId` + `invoke_subagent` subagent linkage, `SYSTEM`/`CHECKPOINT` compaction boundary (`evicted_summary_only`), and mandatory `session.start` snapshot plus `tool.before_execute` (`tool.file_read`) and `model.before_call` live capture hooks.
- `harnesses/opencode/observability.yaml` specifies:
  - Live telemetry: built-in `event-logger.ts` scope, OTel export explicitly marked `verification_status: unverified`, and UI status surfaces.
  - On-disk transcripts: `$XDG_DATA_HOME/opencode/opencode.db` SQLite V2 tables (`session_v2`, `session_message`, `session_part`, `instruction_blob`, `instruction_state`) alongside legacy V1 tables (`session`, `message`, `part`, annotated `stability: deprecated`), `instruction_blob` `core/skill-guidance` and `core/instructions` SHA-256 records, `tool: "skill"` and `tool: "read"` skill loads, `session_v2.parent_id` subagent linkage, `compaction` message with `tail_start_id` (`tail_window_only`), and recommended plugin `setup()` / `session.context` / `compaction.before` / `tool.after_execute` live snapshots.
- `harnesses/codex/observability.yaml` specifies Codex's OTel/logging configuration, session rollout JSONL and rollout-to-SQLite migration (`stability`/`feature_flag` qualifiers), compaction retention behavior, and explicit `unverified`/`unsupported` entries verified from upstream docs and local `codex` CLI inspection.
- Every `verified` or `partial` observability and transcript claim carries claim-level `citations[]` pointing to repo-root `sources.yaml` (`git_span`, `web_doc`, or `local_cli` — zero dangling `experiments/` references); `unsupported` entries permit optional citations; `unverified` entries carry zero citations.

## Transition

- Author `harnesses/{claude-code,antigravity-cli,opencode,codex}/observability.yaml` from [`docs/research/harnesses/observability-and-transcripts.md`](../../../docs/research/harnesses/observability-and-transcripts.md), official docs, and local `codex` inspection, using repo-root `sources.yaml` citations (`git_span`, `web_doc`, `local_cli`).
- Cross-check all cited canonical event IDs, tool IDs, and discovery paths against `canonical/lifecycle.yaml`, `canonical/tools.yaml`, and `harnesses/*/discovery.yaml`.
- Validate all four files offline against `schemas/harness/observability.schema.json` using `check-jsonschema`, `yamllint`, and `scripts/validate-registry.sh`.
