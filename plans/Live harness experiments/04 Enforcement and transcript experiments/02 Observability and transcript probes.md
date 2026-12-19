---
state: proposed
observed-commit: fd64a19
needs:
  - observation-ledger-emitter
  - Harness specification registry/observability-and-transcripts-goal
touches:
  - experiments/observability/
  - sources.yaml
  - harnesses/claude-code/observability.yaml
  - harnesses/antigravity-cli/observability.yaml
  - harnesses/opencode/observability.yaml
  - harnesses/codex/observability.yaml
---

# Observability and transcript probes

## Observed state

Live OTel/CLI-log/`statusLine` outputs, on-disk transcript omissions (Antigravity CLI omitting `<skills>` and `<user_rules>`), truncation differences (`transcript.jsonl` vs. `transcript_full.jsonl`), symlink realpath logging, OpenCode SQLite V2 tables (`instruction_blob`, `session_v2`), Codex rollout/SQLite persistence, and post-compaction skill retention are verified only from one-time manual inspections in [`docs/research/harnesses/observability-and-transcripts.md`](../../../docs/research/harnesses/observability-and-transcripts.md).

## Desired state

- Two-level standalone `tmux` experiments under `experiments/observability/<id>/` verify:
  - **Native OTel, CLI log, and `statusLine` probe:** runs with local OTLP HTTP/file sink or `--log-file` enabled (`CLAUDE_CODE_ENABLE_TELEMETRY=1`, `OTEL_LOG_TOOL_DETAILS=1`) and asserts emitted events (`claude_code.skill_activated`, `claude_code.compaction`, tool logs) plus `statusLine` JSON input schema during a live `tmux` turn.
  - **Skill catalog and rule persistence canary:** launches a session in an isolated temp workspace containing a symlinked marker skill and marker rules file, completes one turn, exits cleanly, and inspects resulting JSONL files or SQLite DBs for verbatim catalog/rules presence, omission, digest format, and symlink vs. resolved realpath.
  - **Skill-load body persistence and truncation probe:** triggers a skill load inside `tmux` and asserts whether the verbatim `SKILL.md` body appears in compact vs. full transcript files (`transcript.jsonl` vs. `transcript_full.jsonl`, Claude Code `.jsonl`, OpenCode `session_part`, Codex rollout/SQLite).
  - **Compaction boundary and post-compaction skill retention probe:** triggers `/compact` inside a live `tmux` session after loading a marker skill, then inspects disk artifacts for compaction markers (`compact_boundary`, `CHECKPOINT`, `compaction` row) and verifies retention mode (`explicitly_reinjected`, `tail_window_only`, or `evicted_summary_only`).
  - **Subagent linkage probe:** invokes a subagent and verifies parent-to-child transcript linkage (`subagents/agent-*.jsonl`, `rootConversationId`, `session_v2.parent_id`).
- Each experiment emits a version-stamped `results.yaml` ledger acting as a 3-state workaround canary (flagging `changed` if Antigravity CLI starts persisting `<skills>`/`<user_rules>` or re-injecting skills post-compaction), registers a `citena.ExperimentWitness` entry in repo-root `sources.yaml`, and backfills matching `source_id` citations into `harnesses/*/observability.yaml`.

## Transition

- Author `spec.yaml`, local file-sink capture helpers, and standalone marker skill/rule fixtures under `experiments/observability/<id>/`.
- Run interactive `tmux` probes (`--allow-llm`) across installed harnesses (`claude`, `agy`, `opencode`, `codex`), parse resulting OTel/log/JSONL/SQLite artifacts with pure assertions, and emit `results.yaml` ledgers.
- Register `citena.ExperimentWitness` entries in `sources.yaml` and backfill `source_id` citations into `harnesses/*/observability.yaml`.
- Validate via `nix flake check` (`scripts/validate-registry.sh`, `yamllint`, `citena verify`) and confirm zero errors.
