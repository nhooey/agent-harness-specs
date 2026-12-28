---
state: implemented
needs:
  - canonical-lifecycle-events
  - harness-hook-mappings
---

# Lifecycle and hooks

## Observed state

[`docs/research/harnesses/lifecycle-events-and-hooks.md`](../../../docs/research/harnesses/lifecycle-events-and-hooks.md) documents verified lifecycle events, hook execution models, capability traits, and single-harness exclusives for Claude Code, Antigravity CLI, and OpenCode in Markdown tables, with no verified audit yet for OpenAI Codex.
No canonical YAML event tree, per-harness hook mappings, or lifecycle JSON Schemas exist.

## Non-goals

- Built-in tool names and argument slots belong to [02 Canonical tools](../02%20Canonical%20tools/_0-overview.md).
- Plugin manifest packaging of hooks belongs to [05 Plugin capabilities](../05%20Plugin%20capabilities/_0-overview.md).
- Native permission rule syntax and OS sandbox policies belong to [06 Permissions and sandboxing](../06%20Permissions%20and%20sandboxing/_0-overview.md).
- Executable hook adapters or stdio shims belong to `agent-plugin-adapters`.

## Rabbit holes

> [!WARNING]
> Do not collapse semantically different hooks under one capability flag; for example, Antigravity CLI's `PostToolUse` `overwriteResult` is blind (it does not receive the original tool output), whereas Claude Code's `PostToolUse` and OpenCode's `tool.execute.after` allow read-modify-write.

- Do not normalize away harness-specific execution semantics (`stdin`/`stdout` JSON with exit code `2` vs. strict camelCase protojson vs. in-process JS/TS `throw`/in-place mutation) — record the wire protocol, per-event input paths, decision encodings, and fail-open/closed policy explicitly in each harness file.
- Do not fabricate mappings for unverified hooks (such as Claude Code `PostModelSwitch` or `TaskCompleted` blocking); keep them explicitly marked `verification_status: unverified` with zero citations.

## Subsystem contract

`03 Lifecycle and hooks` separates the vendor-neutral `<domain>.<boundary>` event tree and schemas from per-harness hook execution models and capability leaves so adding or re-verifying a harness never alters canonical event identifiers.

## Desired state

- `canonical/lifecycle.yaml` defines the full `<domain>.<boundary>` canonical event tree (including distinct `task.*` and `subagent.*` domains), interception semantics (`before_*`, `after_*`, `start`, `end`, `error`, `changed`), standard capability verbs (`observe`, `block`, `ask_user`, `force_ask`, `defer`, `mutate_input`, `mutate_output_blind`, `mutate_output_rmw`, `inject_context`, `veto_stop`), and trait links.
- `harnesses/{claude-code,antigravity-cli,opencode,codex}/lifecycle.yaml` specify each harness's hook execution model, wire protocol, config shape, matcher syntax, timeout defaults, injected hook env vars, multi-hook ordering/conflict semantics, per-event input paths and decision encodings, fail-open/closed defaults, explicit mapping (or `null` with emulation/backfill notes) for every canonical event, harness-exclusive events, and declared `traits`.
- Both canonical and harness lifecycle files validate offline against `schemas/canonical/lifecycle.schema.json` and `schemas/harness/lifecycle.schema.json`.

### Check

- `check-jsonschema --schemafile schemas/canonical/lifecycle.schema.json canonical/lifecycle.yaml` exits `0`.
- `check-jsonschema --schemafile schemas/harness/lifecycle.schema.json harnesses/*/lifecycle.yaml` exits `0`.
- Every canonical event in `canonical/lifecycle.yaml` appears in every harness's `lifecycle.yaml` (mapped or explicitly `unsupported` with gap/backfill notes).
