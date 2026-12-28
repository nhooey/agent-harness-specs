---
state: implemented
needs:
  - canonical-observability-and-transcripts
  - harness-observability-mappings
---

# Observability and transcripts

## Observed state

[`docs/research/harnesses/observability-and-transcripts.md`](../../../docs/research/harnesses/observability-and-transcripts.md) documents live telemetry surfaces (Claude Code OTel `CLAUDE_CODE_ENABLE_TELEMETRY=1`, `OTEL_LOG_TOOL_DETAILS=1`, `statusLine`, `OSC 9;4`; Antigravity `--log-file`; OpenCode `event-logger.ts`), on-disk storage locations, persisted vs. omitted fields, symlink/hash fidelity, compaction markers, post-compaction skill survival, and minimal live snapshot hook matrices for Claude Code, Antigravity CLI, and OpenCode in Markdown tables, with no verified audit yet for OpenAI Codex.
No canonical observability/transcript schema or per-harness YAML mapping exists.

## Non-goals

- Native permission rules and OS sandbox containment belong to [06 Permissions and sandboxing](../06%20Permissions%20and%20sandboxing/_0-overview.md).
- Live hook execution wire formats belong to [03 Lifecycle and hooks](../03%20Lifecycle%20and%20hooks/_0-overview.md).
- Building an offline SQLite transcript indexer or skill-attribution analytics pipeline is external to this data-only registry.

## Rabbit holes

> [!WARNING]
> Do not assume that compact transcript logs contain full tool outputs or skill bodies; Antigravity CLI truncates fields in `transcript.jsonl` and stores verbatim bodies only in `transcript_full.jsonl`, while omitting `<skills>` and `<user_rules>` from both files entirely.

- Do not invent OTel signal names for harnesses without documented OTLP exports; keep OpenCode's OTel status `unverified` and Antigravity CLI's local OTel export explicitly `unsupported` until primary docs confirm otherwise.
- Do not reverse-engineer or rely on undocumented internal binary database schemas (such as Antigravity CLI's internal SQLite DB) without marking them explicitly `verification_status: unverified`.

## Subsystem contract

`07 Observability and transcripts` unifies live telemetry/UI surfaces (OTel metrics/logs/traces, CLI logs, `event-logger.ts`, `statusLine`, `OSC 9;4`) with canonical on-disk transcript elements, persistence fidelity enums, and compaction retention semantics so observability collectors and snapshotters read one cohesive domain.

## Desired state

- `canonical/observability.yaml` defines live telemetry channels, observability signals, UI status surfaces, canonical on-disk transcript elements, persistence fidelity levels (`verbatim`, `truncated`, `digest_only`, `inferred_from_tool`, `omitted`), compaction retention modes (`explicitly_reinjected`, `tail_window_only`, `evicted_summary_only`), and live-capture snapshot gap classifications.
- `harnesses/{claude-code,antigravity-cli,opencode,codex}/observability.yaml` specify each harness's live OTel/logging/status surfaces, exact transcript storage paths and formats, schema version tables/record types, per-element persistence fidelity, symlink/realpath and SHA-256 hash behavior, compaction markers, and mandatory vs. optional live snapshot hooks linked by canonical event IDs from `canonical/lifecycle.yaml`.
- Both canonical and harness observability files validate offline against `schemas/canonical/observability.schema.json` and `schemas/harness/observability.schema.json`.

### Check

- `check-jsonschema --schemafile schemas/canonical/observability.schema.json canonical/observability.yaml` exits `0`.
- `check-jsonschema --schemafile schemas/harness/observability.schema.json harnesses/*/observability.yaml` exits `0`.
- Every live snapshot requirement in `harnesses/*/observability.yaml` references valid canonical event IDs from `canonical/lifecycle.yaml` and tool IDs from `canonical/tools.yaml`.
