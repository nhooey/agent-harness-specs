---
state: implemented
needs:
  - canonical-plugin-model
  - harness-plugin-mappings
---

# Plugin capabilities

## Observed state

Plugin packaging invariants are encoded across Nix derivations in `agent-plugins-nix` (such as Claude Code `.claude-plugin/plugin.json` and `marketplace.json`, Antigravity root `hooks.json` plus `mcp_config.json` and symlink-free plugin directories, OpenCode JS/TS single-file or `package.json` plugins, and Codex plugin layouts), while plugin runtime capabilities (channels, custom tools, subagents, slash commands, skills) have no cross-harness declarative specification in this repository.

## Non-goals

- Hook event interception mechanics belong to [03 Lifecycle and hooks](../03%20Lifecycle%20and%20hooks/_0-overview.md).
- Global scope paths outside plugin bundles belong to [04 Discovery and config](../04%20Discovery%20and%20config/_0-overview.md).
- Nix plugin builders, Home Manager modules, and nix-darwin activation modules remain in `agent-plugins-nix`.
- Portable plugin compilation and adapter code belong to `agent-plugin-adapters`.

## Rabbit holes

> [!WARNING]
> Do not conflate **packaging constraints** (such as symlink-free copies, root-level vs. nested `hooks.json`, or marketplace registry indirection) with **runtime capabilities** (such as whether a plugin can register custom tools, MCP servers, or push channels); model both axes distinctly so `agent-plugins-nix` and `agent-plugin-adapters` can consume them cleanly.

- Do not mirror transient marketplace catalog UI metadata or store-ranking fields; focus strictly on manifest schemas, shippable capability surfaces, packaging invariants, and activation mechanisms.

## Subsystem contract

`05 Plugin capabilities` separates the canonical model of shippable plugin surfaces and packaging constraints from per-harness manifest and activation leaves so `agent-plugins-nix` and `agent-plugin-adapters` query capability gaps without hardcoding vendor assumptions.

## Desired state

- `canonical/plugins.yaml` defines every portable plugin capability surface, manifest/distribution axis (manifest file, marketplace indirection, symlink constraints, hook-path constraints, version pinning), and upgrade/reload model.
- `harnesses/{claude-code,antigravity-cli,opencode,codex}/plugins.yaml` specify exact manifest formats, supported vs. unsupported plugin capability surfaces, packaging invariants (for example symlink-free requirement or root `hooks.json`), activation surfaces, and fidelity gaps.
- Both canonical and harness plugin specs validate offline against `schemas/canonical/plugins.schema.json` and `schemas/harness/plugins.schema.json`.

### Check

- `check-jsonschema --schemafile schemas/canonical/plugins.schema.json canonical/plugins.yaml` exits `0`.
- `check-jsonschema --schemafile schemas/harness/plugins.schema.json harnesses/*/plugins.yaml` exits `0`.
- Every packaging invariant enforced in `agent-plugins-nix` for Claude Code, Antigravity CLI, OpenCode, and Codex is represented explicitly as structured data in `harnesses/*/plugins.yaml`.
