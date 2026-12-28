---
state: in-progress
observed-commit: d01dc6f
needs:
  - observation-ledger-emitter
  - Harness specification registry/discovery-and-config-goal
touches:
  - experiments/discovery/
  - sources.yaml
  - harnesses/claude-code/discovery.yaml
  - harnesses/antigravity-cli/discovery.yaml
  - harnesses/opencode/discovery.yaml
  - harnesses/codex/discovery.yaml
---

# Discovery and symlink probes

## Observed state

Zero-LLM probes under `experiments/discovery/{symlink-and-readonly-store,rules-and-skill-precedence,root-env-overrides}/` verify symlinked read-only store tolerance across `antigravity-cli`, `claude-code`, `codex`, and `opencode`, Codex rule precedence and skill collision behavior, and root environment overrides (`CLAUDE_CONFIG_DIR`, `CODEX_HOME`, `OPENCODE_CONFIG_DIR`).
Interactive `single_turn_llm` probes for cross-harness personal-vs-project skill shadowing, `.agents/rules/` loading, and live `tmux` mid-session skill reload remain pending.

## Desired state

- Two-level standalone experiments under `experiments/discovery/<id>/` verify:
  - **Skill scope precedence:** places identically named marker skills in isolated personal and project scopes and records which copy wins in each harness.
  - **Symlink & read-only store tolerance:** symlinks a read-only (`chmod -R a-w`) skill directory and `.claude/skills -> ../.agents/skills` into the temp workspace and verifies discovery and logged path format (symlink vs. resolved realpath vs. `file://` URI gated by `release_range: {since: "v1.5.30"}`).
  - **Rule file discovery:** places marker `AGENTS.md`, `CLAUDE.md`, `GEMINI.md`, and `.agents/rules/` files in the temp workspace and records which files each harness loads.
  - **Mid-session reload canary:** adds a skill file after startup inside a live `tmux` session and checks whether the harness discovers it without restarting.
- Each experiment emits a version-stamped `results.yaml` ledger validated in two passes against `<citena-schemas>/ledger.schema.json` and `schemas/experiment-details.schema.json`, registers a `citena.ExperimentWitness` entry in repo-root `sources.yaml`, and backfills matching `source_id` citations into `harnesses/*/discovery.yaml`.

## Transition

- Author `spec.yaml` and standalone marker skill/rule fixtures under `experiments/discovery/<id>/`.
- Run zero-LLM and interactive `tmux` probes across installed harnesses (`claude`, `agy`, `opencode`, `codex`) and record `results.yaml` ledgers.
- Register `citena.ExperimentWitness` entries in `sources.yaml` and backfill `source_id` citations into `harnesses/*/discovery.yaml`.
- Validate via `nix flake check` (`scripts/validate-registry.sh`, `yamllint`, `citena verify`) and confirm zero errors.
