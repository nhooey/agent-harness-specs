---
state: approved
observed-commit: fd64a19
needs:
  - registry-layout-and-envelope
touches:
  - canonical/traits.yaml
  - schemas/canonical/traits.schema.json
---

# Capability traits and fallback model

## Observed state

Capability traits (`trait:stop_veto`, `trait:compaction_guard`, `trait:permission_intercept`, `trait:per_llm_call_transform`, `trait:governance_lifecycle`, `trait:runtime_shaping`) and fallback ladders (`sandbox.fs_deny_read` -> `harness.pre_tool_use.shell` -> `skill.prose`) are described in prose inside [`docs/synthesis.md`](../../../docs/synthesis.md) and [`docs/research/harnesses/lifecycle-events-and-hooks.md`](../../../docs/research/harnesses/lifecycle-events-and-hooks.md), with no machine-readable registry or schema.

## Desired state

- `canonical/traits.yaml` defines three structured sections:
  - **Portable baseline capabilities:** universal guarantees shared across target harnesses bound directly to `canonical/lifecycle.yaml` event IDs (`tool.before_execute`, `tool.after_execute`, `session.start`, `prompt.before_submit`, and observe-only `turn.idle` / `turn.before_stop`).
  - **Optional capability traits:** typed `trait_id` (`^trait:[a-z][a-z0-9_]*$`) identifiers with stable descriptions, required domain primitives, and known degradation modes (`trait:stop_veto`, `trait:compaction_guard`, `trait:permission_intercept`, `trait:per_llm_call_transform`, `trait:governance_lifecycle`, `trait:runtime_shaping`, `trait:native_otel`, `trait:post_tool_read_modify_write`, `trait:push_channels`).
  - **Enforcement fallback-ladder layers:** ordered layer vocabulary (`os_sandbox`, `harness_permission`, `harness_hook`, `git_hook`, `build_check`, `forge_policy`, `skill_prose`) with determinism and latency classes, explicitly binding `os_sandbox` and `harness_permission` to Domain `06` (`canonical/permissions-sandbox.yaml`) `sandbox.*`/`perm.*` IDs and `harness_hook` to Domain `03` (`canonical/lifecycle.yaml`) event IDs for downstream compliance compilers (`agent-skills-citena`).
- `schemas/canonical/traits.schema.json` validates `canonical/traits.yaml` offline with `additionalProperties: false` and `$ref: "../common.schema.json#/$defs/trait_id"`.

## Transition

- Create `schemas/canonical/traits.schema.json` referencing `../common.schema.json`.
- Author `canonical/traits.yaml` capturing the lifecycle-bound portable baseline, optional `trait:*` catalog, and `perm.*`/`sandbox.*`-linked fallback-ladder layer definitions using [`docs/synthesis.md`](../../../docs/synthesis.md) and [`docs/research/prior-art/citena-alignment.md`](../../../docs/research/prior-art/citena-alignment.md) as historical context.
- Validate `canonical/traits.yaml` offline with `check-jsonschema` and `yamllint`.
