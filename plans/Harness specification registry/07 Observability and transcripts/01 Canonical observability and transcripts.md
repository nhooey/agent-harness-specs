---
state: approved
observed-commit: fd64a19
needs:
  - canonical-lifecycle-events
  - canonical-scopes-and-artifacts
touches:
  - canonical/observability.yaml
  - schemas/canonical/observability.schema.json
  - schemas/harness/observability.schema.json
---

# Canonical observability and transcripts

## Observed state

Live telemetry surfaces, transcript persistence dimensions, compaction retention modes, and live-capture mitigations exist only as comparison tables and prose notes in [`docs/research/harnesses/observability-and-transcripts.md`](../../../docs/research/harnesses/observability-and-transcripts.md).
No canonical YAML specification or JSON Schema exists for observability or transcript elements.

## Desired state

- `canonical/observability.yaml` defines two cohesive subsections:
  - **Live telemetry and UI feedback:**
    - Telemetry channels (`telemetry.otel_metrics`, `telemetry.otel_logs`, `telemetry.otel_traces`, `telemetry.cli_log_file`, `telemetry.internal_event_bus`).
    - Observability signals required for skill attribution and cost tracking (`signal.skill_activated`, `signal.instructions_loaded`, `signal.compaction`, `signal.tool_details`, `signal.cost_tokens`).
    - Interactive status surfaces (`ui.status_line`, `ui.osc_progress` / `OSC 9;4`).
  - **On-disk transcripts and compaction:**
    - Storage metadata fields: `format` (`jsonl`, `sqlite`, `json`), `append_only`, `truncation_variants`, `subagent_storage_model` (`separate_file`, `parent_fk_row`, `inline`).
    - Canonical transcript elements: `transcript.skill_catalog`, `transcript.rules_instructions`, `transcript.skill_load_event`, `transcript.skill_body`, `transcript.tool_call`, `transcript.tool_result`, `transcript.subagent_link`, `transcript.compaction_boundary`, `transcript.post_compaction_skills`.
    - Fidelity enums:
      - Persistence fidelity: `verbatim`, `truncated`, `digest_only`, `inferred_from_tool`, `omitted`.
      - Path fidelity: `resolved_realpath`, `symlink_path`, `discovery_dir_only`, `none`.
      - Hash fidelity: `sha256_full`, `truncated_digest`, `none`.
      - Compaction retention: `explicitly_reinjected`, `tail_window_only`, `evicted_summary_only`.
    - Live-capture gap model: structured `live_capture_requirements` entries linking each blind spot to the canonical `lifecycle` event and optional `tool` matcher required to close it (`mandatory` vs. `recommended`).
- `schemas/canonical/observability.schema.json` and `schemas/harness/observability.schema.json` validate canonical and per-harness files offline with `additionalProperties: false`, optional `stability`/`deprecated_in`/`feature_flag`, and `verification_status` ↔ `citations[]` cardinality (`verified`/`partial` require `minItems: 1`, `unsupported` permits optional citations, `unverified` forbids citations; citation objects are validated in pass 2 against `citena`'s exported `citations.schema.json`).

## Transition

- Create `schemas/canonical/observability.schema.json` and `schemas/harness/observability.schema.json` referencing `../common.schema.json`.
- Author `canonical/observability.yaml` encoding all live telemetry channels, observability signals, UI status surfaces, transcript elements, fidelity enums, and live-capture gap structures.
- Validate `canonical/observability.yaml` offline with `check-jsonschema` and `yamllint`.
