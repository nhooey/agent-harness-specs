---
state: implemented
needs:
  - canonical-scopes-and-artifacts
  - harness-discovery-mappings
---

# Discovery and config

## Observed state

Discovery paths, scope precedence, and symlink behavior are scattered across external repositories (`agent-skills-nix` `lib/agent-profiles.nix`, `agent-plugins-nix` activation modules) and partial notes in [`docs/research/harnesses/observability-and-transcripts.md`](../../../docs/research/harnesses/observability-and-transcripts.md) (such as Claude Code's `enterprise > personal > project > plugin` skill precedence and Antigravity CLI's `GEMINI.md`/`AGENTS.md`/`.agents/rules/*`).
No centralized declarative specification of config surfaces, discovery paths, or precedence rules exists.

## Non-goals

- Plugin-internal manifest layouts and package invariants belong to [05 Plugin capabilities](../05%20Plugin%20capabilities/_0-overview.md).
- On-disk session transcripts, live telemetry, and databases belong to [07 Observability and transcripts](../07%20Observability%20and%20transcripts/_0-overview.md).
- Home Manager, nix-darwin, or direnv activation modules belong to `agent-skills-nix` and `agent-plugins-nix`.

## Rabbit holes

> [!WARNING]
> Do not confuse **merge** semantics (such as layered rules or hooks across scopes) with **shadow/override** semantics (such as Claude Code's flat skill namespace where a personal-scope skill silently shadows a project-scope skill of the same name).

- Do not hardcode user-specific home paths (such as `/Users/<user>`); express all paths using canonical variables (`$HOME`, `$XDG_CONFIG_HOME`, `$XDG_DATA_HOME`, `$PROJECT_ROOT`, macOS `/Library/Application Support/...`, Linux `/etc/...`).
- Do not conflate raw Antigravity CLI (`agy`) discovery behavior with the Nix `agy-env` wrapper's synthetic `.agents/skills.json` generation; model raw harness discovery as authoritative and note wrapper deltas explicitly.

## Subsystem contract

`04 Discovery and config` separates the canonical scope, placeholder, artifact-class, traversal, format, and collision-mode vocabulary from per-harness filesystem path and precedence mappings so `agent-skills-nix` and `agent-plugins-nix` share one vendor-neutral discovery model.

## Desired state

- `canonical/discovery.yaml` defines canonical scopes (`org`, `personal`, `project`, `project_local`, `plugin`, `builtin`), root override env vars, traversal modes, path placeholder tokens, artifact classes, declared manifest tiers, file formats, drop-in directories, rule triggers, and collision resolution semantics.
- `harnesses/{claude-code,antigravity-cli,opencode,codex}/discovery.yaml` record verified per-scope paths (macOS and Linux where they differ), exact precedence order, symlink and read-only Nix-store compatibility, and mid-session reload behavior.
- Both canonical and harness discovery specs validate offline against `schemas/canonical/discovery.schema.json` and `schemas/harness/discovery.schema.json`.

### Check

- `check-jsonschema --schemafile schemas/canonical/discovery.schema.json canonical/discovery.yaml` exits `0`.
- `check-jsonschema --schemafile schemas/harness/discovery.schema.json harnesses/*/discovery.yaml` exits `0`.
- No discovery file contains hardcoded local user home paths or host-specific identifiers.
