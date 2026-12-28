---
state: implemented
observed-commit: fd64a19
needs:
  - canonical-scopes-and-artifacts
  - citations-and-experiment-ledger
touches:
  - harnesses/claude-code/discovery.yaml
  - harnesses/antigravity-cli/discovery.yaml
  - harnesses/opencode/discovery.yaml
  - harnesses/codex/discovery.yaml
---

# Harness discovery mappings

## Observed state

Per-harness discovery paths and quirks are split across upstream docs, `agent-skills-nix` (`lib/agent-profiles.nix`), `agent-plugins-nix` (Home Manager and nix-darwin modules), and partial notes in [`docs/research/harnesses/observability-and-transcripts.md`](../../../docs/research/harnesses/observability-and-transcripts.md).
No unified YAML discovery specifications exist in `agent-harness-specs`.

## Desired state

- `harnesses/claude-code/discovery.yaml` maps every artifact class across `scope.org` (`/Library/Application Support/ClaudeCode/managed-settings.d/` `drop_in_dir` on macOS, `/etc/claude-code/` on Linux), `scope.personal` (`$HOME/.claude/`, overridden via `CLAUDE_CONFIG_DIR`), `scope.project` (`$PROJECT_ROOT/.claude/`, `CLAUDE.md`, `.mcp.json`), `scope.project_local` (`settings.local.json`), `scope.plugin`, and `scope.builtin`, recording `cwd_to_root` traversal, `file_format` (`json`/`markdown`), `rule_triggers`, exact skill precedence (`org > personal > project > plugin`), `AGENTS.md` vs. `CLAUDE.md` behavior, symlink support, and mid-session reload triggers.
- `harnesses/antigravity-cli/discovery.yaml` maps every artifact class across `scope.org`, `scope.personal` (explicitly distinguishing global discovery under `$HOME/.gemini/config/` for `skills/`, `rules/`, `plugins/`, `plugins.json`, `config.json` from CLI-specific paths under `$HOME/.gemini/antigravity-cli/`), `scope.project` (`$PROJECT_ROOT/.agents/skills/`, `.agents/rules/*`, `GEMINI.md`, `AGENTS.md`, `hooks.json`), `scope.plugin`, and `scope.builtin`, recording `cwd_to_root` traversal, `declared_manifest_tier` (`skills.json`, `rules.json`, `plugins.json`), `rule_triggers` (`always_on`, `model_decision`, `glob_scoped`), symlink-free plugin directory requirements, startup-only skill discovery, `file://` URI path normalization (`release_range: {since: "v1.5.30"}`), and the boundary between raw `agy` discovery and the Nix `agy-env` wrapper.
- `harnesses/opencode/discovery.yaml` maps every artifact class across `scope.personal` (`$XDG_CONFIG_HOME/opencode/opencode.json` with `file_format: jsonc`, `$XDG_CONFIG_HOME/opencode/plugins/`, overridden via `OPENCODE_CONFIG_DIR`), `scope.project` (`opencode.json`, `.opencode/`, `.agents/skills/`, `AGENTS.md`), `scope.plugin`, and `scope.builtin`, explicitly marking any unverified org-level or symlink edge cases with `verification_status: unverified`.
- `harnesses/codex/discovery.yaml` maps every artifact class across `scope.personal` (`$HOME/.codex/`, overridden via `CODEX_HOME`, `config.toml` with `file_format: toml`), `scope.project` (`AGENTS.md`, `.codex/`, `.agents/skills/`), `scope.plugin`, and `scope.builtin`, recording `traversal_mode`, `stability`/`feature_flag` qualifiers, and explicit `unsupported`/`unverified` entries.
- Every `verified` or `partial` discovery and precedence claim carries claim-level `citations[]` (and `release_range` tags where applicable) pointing to repo-root `sources.yaml` (`git_span`, `web_doc`, or `local_cli` — zero dangling `experiments/` references); `unsupported` entries permit optional citations; `unverified` entries carry zero citations.

## Transition

- Cross-check official documentation, local installed harness docs (`agy-customizations/SKILL.md`, Claude Code docs, OpenCode docs, `codex` CLI/docs), `agent-skills-nix`, and `agent-plugins-nix` for exact paths, `root_env_overrides`, `traversal_mode`, `declared_manifest_tier`, `file_format`, `drop_in_dir`, `rule_triggers`, precedence rules, and symlink constraints.
- Author `harnesses/{claude-code,antigravity-cli,opencode,codex}/discovery.yaml` with repo-root `sources.yaml` citations (`git_span`, `web_doc`, `local_cli`).
- Validate all four files offline against `schemas/harness/discovery.schema.json` using `check-jsonschema`, `yamllint`, and `scripts/validate-registry.sh`.
