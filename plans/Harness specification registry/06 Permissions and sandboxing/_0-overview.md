---
state: implemented
needs:
  - canonical-enforcement-and-sandboxing
  - harness-enforcement-mappings
---

# Permissions and sandboxing

## Observed state

Native permission rules (Claude Code `permissions.deny`, Antigravity `force_ask` and `permissionOverrides`, OpenCode `permission.ask`, Codex sandbox and approval flags) and OS sandbox wrappers (macOS Seatbelt / `sandbox-exec`, Linux bubblewrap/Landlock, `agent-safehouse`, `sandbox-runtime`, `nono`) are documented in prose across [`docs/research/prior-art/compliance-and-enforcement-tools.md`](../../../docs/research/prior-art/compliance-and-enforcement-tools.md) and [`docs/research/harnesses/lifecycle-events-and-hooks.md`](../../../docs/research/harnesses/lifecycle-events-and-hooks.md).
No declarative YAML spec or schema exists for enforcement capabilities or OS sandbox boundaries.

## Non-goals

- Live observability surfaces (OTel metrics/logs/traces, CLI `--log-file`, `event-logger.ts`, `statusLine`, `OSC 9;4`) and post-hoc on-disk transcripts belong to [07 Observability and transcripts](../07%20Observability%20and%20transcripts/_0-overview.md).
- Specific repository policy rules, secret-scanning regexes, or `ast-grep` lint definitions belong to `agent-skills-citena` and skill repositories.
- OS-specific Seatbelt `.sb` profiles or Landlock runtime wrappers are external enforcement tools, not data stored here (this domain records only how harnesses integrate with or bypass OS sandboxes).

## Rabbit holes

> [!WARNING]
> Do not treat native `permissions.deny` rules as equivalent to kernel-level OS sandboxing; [`docs/research/prior-art/compliance-and-enforcement-tools.md`](../../../docs/research/prior-art/compliance-and-enforcement-tools.md) documents that declarative file-deny rules are bypassed by compound shell commands, so the spec must record bypass boundaries explicitly.

- Do not mix live telemetry or TUI status surfaces into enforcement specs; keeping security boundaries isolated in `permissions-sandbox.yaml` prevents TUI/telemetry churn from touching compliance fallback tables.

## Subsystem contract

`06 Permissions and sandboxing` separates canonical permission-gate, sandbox-boundary, and bypass-surface taxonomies from per-harness enforcement leaves so compliance compilers (`agent-skills-citena`) compute deterministic fallback ladders aligned with `canonical/traits.yaml`.

## Desired state

- `canonical/permissions-sandbox.yaml` defines canonical permission decision semantics, declarative rule classes (`perm.*`), sandbox integration modes (`sandbox.*`), and structured `bypass_surface` classes aligned with `canonical/traits.yaml`, `canonical/tools.yaml`, and `canonical/lifecycle.yaml`.
- `harnesses/{claude-code,antigravity-cli,opencode,codex}/permissions-sandbox.yaml` capture each harness's native permission rules, approval-cache bypass behavior (`force_ask` / `BypassSandbox` / hook trust flags), built-in OS sandbox integration, and known bypass limits.
- Both canonical and harness files validate offline against `schemas/canonical/permissions-sandbox.schema.json` and `schemas/harness/permissions-sandbox.schema.json`.

### Check

- `check-jsonschema --schemafile schemas/canonical/permissions-sandbox.schema.json canonical/permissions-sandbox.yaml` exits `0`.
- `check-jsonschema --schemafile schemas/harness/permissions-sandbox.schema.json harnesses/*/permissions-sandbox.yaml` exits `0`.
- Every enforcement surface declares its determinism boundary and known bypass conditions explicitly.
