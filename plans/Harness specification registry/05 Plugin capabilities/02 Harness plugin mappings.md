---
state: implemented
observed-commit: fd64a19
needs:
  - canonical-plugin-model
  - citations-and-experiment-ledger
touches:
  - harnesses/claude-code/plugins.yaml
  - harnesses/antigravity-cli/plugins.yaml
  - harnesses/opencode/plugins.yaml
  - harnesses/codex/plugins.yaml
---

# Harness plugin mappings

## Observed state

Plugin conventions for Claude Code, Antigravity CLI, OpenCode, and OpenAI Codex are documented across upstream references and implemented in Nix inside `agent-plugins-nix` and `agentelegraph/flake.nix`, with no declarative YAML specification in this repository.

## Desired state

- `harnesses/claude-code/plugins.yaml` specifies `.claude-plugin/plugin.json` manifest layout, `.claude-plugin/marketplace.json` distribution and symlink-free packaging requirements, `hooks/hooks.json`, `.mcp.json`, `skills/`, `commands/`, `agents/`, MCP push channels (`trait:push_channels`), org-managed (`managed-settings.d/`) vs. user activation, and unsupported surfaces (`plugin.custom_tools`, `plugin.runtime_transforms`, `plugin.tui`).
- `harnesses/antigravity-cli/plugins.yaml` specifies `plugin.json` manifest layout, root-level `hooks.json` invariant, `mcp_config.json`, `skills/`, flat one-level symlink-free directory layout under `$HOME/.gemini/config/plugins/` plus `$HOME/.gemini/config/plugins.json` registration (`inherits` and entries), and explicit `unsupported` gaps (such as `plugin.push_channels`, `plugin.custom_tools`, `plugin.runtime_transforms`, `plugin.tui`).
- `harnesses/opencode/plugins.yaml` specifies JS/TS in-process plugin packaging (single-file `.js`/`.ts` or `package.json` directory under `$XDG_CONFIG_HOME/opencode/plugins/`), `@opencode/plugin` Promise/Effect V2 export contract, full support for `plugin.hooks`, `plugin.custom_tools`, `plugin.runtime_transforms`, and `plugin.tui`, and explicit gaps or separate surfaces for declarative `SKILL.md`/MCP bundling.
- `harnesses/codex/plugins.yaml` specifies Codex's plugin manifest/activation surfaces, MCP/skill/hook bundling constraints under `$CODEX_HOME`, `stability`/`feature_flag` qualifiers, and explicit `unsupported`/`unverified` surfaces verified against upstream docs, local `codex`, and `agent-plugins-nix`.
- Every `verified` or `partial` plugin capability and packaging invariant carries claim-level `citations[]` pointing to repo-root `sources.yaml` (`git_span`, `web_doc`, or `local_cli` — zero dangling `experiments/` references); `unsupported` entries permit optional citations; `unverified` entries carry zero citations.

## Transition

- Verify plugin manifests, capability surfaces, and packaging quirks against upstream documentation (Claude Code plugins docs, Antigravity plugins/customizations docs, OpenCode `@opencode/plugin` V2 docs, Codex docs/CLI) and cross-check with `agent-plugins-nix`.
- Author `harnesses/{claude-code,antigravity-cli,opencode,codex}/plugins.yaml` using canonical `$HOME/` and `$XDG_CONFIG_HOME/` placeholders and repo-root `sources.yaml` citations (`git_span`, `web_doc`, `local_cli`).
- Validate all four files offline against `schemas/harness/plugins.schema.json` using `check-jsonschema`, `yamllint`, and `scripts/validate-registry.sh`.
