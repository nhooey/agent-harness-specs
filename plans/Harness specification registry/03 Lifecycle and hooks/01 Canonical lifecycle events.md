---
state: implemented
observed-commit: fd64a19
needs:
  - capability-traits-and-fallback-model
  - canonical-tool-taxonomy
touches:
  - canonical/lifecycle.yaml
---

# Canonical lifecycle events

## Observed state

[`docs/synthesis.md`](../../../docs/synthesis.md) and [`docs/research/prior-art/harness-spec-registries.md`](../../../docs/research/prior-art/harness-spec-registries.md) define the `<domain>.<boundary>` naming axes in prose, and [`docs/research/harnesses/lifecycle-events-and-hooks.md`](../../../docs/research/harnesses/lifecycle-events-and-hooks.md) groups observed events into 3-of-3, 2-of-3, and 1-of-3 clusters.
No canonical YAML event tree or JSON Schema exists.

## Desired state

- `canonical/lifecycle.yaml` defines the hierarchical `<domain>.<boundary>` canonical event tree covering:
  - **`session.*`:** `session.start`, `session.end`, `session.setup`, `session.config_changed`, `session.cwd_changed`, `session.directory_added`, `session.instructions_loaded`, `session.worktree_created`, `session.worktree_removed`, `session.file_changed`, `session.shell_env`.
  - **`prompt.*`:** `prompt.before_submit`, `prompt.before_command_expand`, `prompt.after_command_execute`.
  - **`model.*`:** `model.before_call`, `model.after_call`, `model.before_switch`, `model.after_switch`, `model.system_transform`, `model.messages_transform`, `model.tool_definition_transform`.
  - **`tool.*`:** `tool.before_execute`, `tool.after_execute`, `tool.after_failure`, `tool.after_batch`, `tool.before_skill_shell`.
  - **`permission.*`:** `permission.before_ask`, `permission.denied`, `permission.elicitation_before`, `permission.elicitation_after`.
  - **`compaction.*`:** `compaction.before`, `compaction.after`.
  - **`subagent.*`:** `subagent.start`, `subagent.stop`, `subagent.teammate_idle`.
  - **`task.*`:** `task.created`, `task.completed`.
  - **`turn.*`:** `turn.before_stop`, `turn.idle`, `turn.error`, `turn.interrupt`, `turn.notification`.
- Each canonical event specifies `domain`, `boundary_kind` (`intercept_before`, `intercept_after`, `lifecycle_transition`, `transform`), `synchronous_capable`, `supported_capabilities`, `associated_trait` (nullable, referencing `trait_id`), and `description`.
- `:ahs/CanonicalLifecycle` (`schemas/canonical.clj`) and `:ahs/HarnessLifecycle` (`schemas/harness.clj`) — exported offline to `canonical/lifecycle.schema.json` and `harness/lifecycle.schema.json` — enforce strict closed Malli and Draft 2020-12 validation, including:
  - Execution-model descriptors: `handler_types`, `wire_protocol`, `fail_policy`, `config_shape` (`flat | grouped | code_export`), `matcher_model`, `matcher_syntax`, `timeout_defaults`, `hook_env_vars` (such as `PLUGIN_ROOT`, `PLUGIN_DATA`), and `multi_hook_semantics` (`execution_order`, `decision_precedence`, `mutation_precedence`).
  - Per-event mapping records: `native_name`, `input_paths` (such as `tool_name`/`tool_input` vs. `toolCall.name`/`toolCall.args`), `decision_encodings` (such as `decision: "block"` vs. inverted `decision: "continue"` vs. `terminationBehavior`), optional `stability`/`deprecated_in`/`feature_flag`, fidelity `gaps`, `harness_exclusives`, and `verification_status` ↔ `citations[]` cardinality (`verified`/`partial` require `minItems: 1`, `unsupported` permits optional citations, `unverified` forbids citations; citation objects are validated in pass 2 against `citena`'s exported `citations.schema.json`).

## Transition

- Define `:ahs/CanonicalLifecycle` in `schemas/canonical.clj` and `:ahs/HarnessLifecycle` in `schemas/harness.clj`.
- Author `canonical/lifecycle.yaml` synthesizing every shared and subset-shared event from [`docs/research/harnesses/lifecycle-events-and-hooks.md`](../../../docs/research/harnesses/lifecycle-events-and-hooks.md) (with `task.created` and `task.completed` under `task.*`) plus cross-reference slots for `canonical/traits.yaml` and `canonical/tools.yaml`.
- Validate `canonical/lifecycle.yaml` offline via `bb -m registry.validate` and `yamllint`.
