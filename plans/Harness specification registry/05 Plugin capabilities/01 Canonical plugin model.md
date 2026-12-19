---
state: approved
observed-commit: fd64a19
needs:
  - canonical-lifecycle-events
  - canonical-scopes-and-artifacts
touches:
  - canonical/plugins.yaml
  - schemas/canonical/plugins.schema.json
  - schemas/harness/plugins.schema.json
---

# Canonical plugin model

## Observed state

No canonical taxonomy of coding-agent plugin capabilities, manifest surfaces, or packaging invariants exists in the repository.

## Desired state

- `canonical/plugins.yaml` defines:
  - **Plugin capability surfaces:**
    - `plugin.hooks`: lifecycle hook declarations bundled inside the plugin.
    - `plugin.skills`: `SKILL.md` directories bundled and auto-discovered from the plugin.
    - `plugin.commands`: user-invocable slash commands.
    - `plugin.mcp_servers`: MCP server entries wired automatically when the plugin activates.
    - `plugin.custom_tools`: in-process or native tool registrations beyond MCP.
    - `plugin.subagents`: named subagent definitions or personas.
    - `plugin.rules`: system/instruction fragments contributed by the plugin.
    - `plugin.push_channels`: asynchronous server-to-harness push channels (such as MCP `notifications/claude/channel`).
    - `plugin.runtime_transforms`: in-process transforms over system prompt, messages, tool definitions, or shell environment.
    - `plugin.tui`: custom TUI panels, status badges, or themes.
  - **Packaging & distribution invariants:** manifest path & format, marketplace/index requirement, symlink tolerance inside plugin root, read-only Nix-store tolerance, hook-file path rules, and activation scope support (`scope.org`, `scope.personal`, `scope.project`).
- `schemas/canonical/plugins.schema.json` and `schemas/harness/plugins.schema.json` validate the model and per-harness plugin specs offline with `additionalProperties: false`, optional `stability`/`deprecated_in`/`feature_flag`, and `verification_status` ↔ `citations[]` cardinality (`verified`/`partial` require `minItems: 1`, `unsupported` permits optional citations, `unverified` forbids citations; citation objects are validated in pass 2 against `citena`'s exported `citations.schema.json`).

## Transition

- Create `schemas/canonical/plugins.schema.json` and `schemas/harness/plugins.schema.json` referencing `../common.schema.json`.
- Author `canonical/plugins.yaml` covering all plugin capability surfaces and packaging invariants.
- Validate `canonical/plugins.yaml` offline with `check-jsonschema` and `yamllint`.
