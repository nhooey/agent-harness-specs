---
state: implemented
observed-commit: fd64a19
needs:
  - canonical-lifecycle-events
touches:
  - canonical/permissions-sandbox.yaml
---

# Canonical enforcement and sandboxing

## Observed state

No canonical YAML specification or JSON Schema exists for native harness permission controls, OS sandbox integration modes, or enforcement bypass surfaces.

## Desired state

- `canonical/permissions-sandbox.yaml` defines the cohesive enforcement and sandboxing taxonomy linked directly to fallback-ladder layers in `canonical/traits.yaml`:
  - **Declarative permission rule classes:** `perm.tool_allow`, `perm.tool_deny`, `perm.tool_ask`, `perm.fs_deny_read`, `perm.fs_deny_write`, `perm.shell_command_pattern`, `perm.bypass_cache` (bound to the `harness_permission` fallback layer).
  - **Built-in sandbox capabilities:** `sandbox.os_exec`, `sandbox.fs_isolation`, `sandbox.network_isolation`, `sandbox.per_call_escape_hatch` (bound to the `os_sandbox` fallback layer).
  - **Structured `bypass_surface` taxonomy:** `compound_shell_command`, `symlink_traversal`, `subagent_inheritance`, `hook_trust_bypass` so fallback compilers know when to escalate from harness permissions to OS sandboxes.
- `:ahs/CanonicalPermissionsSandbox` (`schemas/canonical.clj`) and `:ahs/HarnessPermissionsSandbox` (`schemas/harness.clj`) — exported offline to `canonical/permissions-sandbox.schema.json` and `harness/permissions-sandbox.schema.json` — validate both canonical and per-harness files with `{:closed true}`, optional `stability`/`deprecated_in`/`feature_flag`, and `verification_status` ↔ `citations[]` cardinality (`verified`/`partial` require `minItems: 1`, `unsupported` permits optional citations, `unverified` forbids citations; citation objects are validated in pass 2 against `citena`'s exported `citations.schema.json`).

## Transition

- Define `:ahs/CanonicalPermissionsSandbox` in `schemas/canonical.clj` and `:ahs/HarnessPermissionsSandbox` in `schemas/harness.clj`.
- Author `canonical/permissions-sandbox.yaml` aligned with `canonical/traits.yaml`, `canonical/tools.yaml`, and `canonical/lifecycle.yaml`.
- Validate `canonical/permissions-sandbox.yaml` offline via `bb -m registry.validate` and `yamllint`.
