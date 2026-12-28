---
state: in-progress
observed-commit: d01dc6f
needs:
  - observation-ledger-emitter
  - Harness specification registry/plugin-capabilities-goal
touches:
  - experiments/plugins/
  - sources.yaml
  - harnesses/claude-code/plugins.yaml
  - harnesses/antigravity-cli/plugins.yaml
  - harnesses/opencode/plugins.yaml
  - harnesses/codex/plugins.yaml
---

# Plugin loading probes

## Observed state

Zero-LLM probes under `experiments/plugins/{agent-plugins-layout,plugin-hooks-path,plugin-symlink-escape,plugin-readonly-store}/` verify portable Agent Plugins layout handling, root `hooks.json` vs. `hooks/hooks.json` invariants, symlink escape confinement, and `chmod -R a-w` read-only store validation and installation across installed harnesses.
Live `tmux` plugin activation probes launching a fixture plugin with a `SessionStart` marker hook and marker skill remain pending.

## Desired state

- Two-level standalone experiments under `experiments/plugins/<id>/` verify:
  - **Manifest and validation CLI parity (`zero_llm`):** runs native validators (`claude plugin validate`, `agy plugin validate --strict --json`, OpenCode plugin load check, Codex plugin layout check) against valid and intentionally invalid standalone fixture plugins.
  - **Symlink-free packaging canary:** tests whether symlinked entries inside a plugin bundle are accepted or rejected in Claude Code, Antigravity CLI, OpenCode, and Codex.
  - **Root vs. nested `hooks.json` invariant:** confirms Antigravity CLI's root `hooks.json` requirement vs. Claude Code's `hooks/hooks.json`.
  - **Live plugin activation in `tmux`:** launches each harness in an isolated `tmux` session with a minimal fixture plugin shipping a `SessionStart` marker hook and marker skill, verifying both activate.
- Each experiment emits a version-stamped `results.yaml` ledger validated in two passes against `<citena-schemas>/ledger.schema.json` and `schemas/experiment-details.schema.json`, registers a `citena.ExperimentWitness` entry in repo-root `sources.yaml`, and backfills matching `source_id` citations into `harnesses/*/plugins.yaml`.

## Transition

- Author standalone minimal plugin fixtures and `spec.yaml` files under `experiments/plugins/<id>/` (borrowing verified invariants from `agent-plugins-nix`).
- Run zero-LLM validation probes and `tmux` startup activation probes across installed harnesses (`claude`, `agy`, `opencode`, `codex`) and emit `results.yaml` ledgers.
- Register `citena.ExperimentWitness` entries in `sources.yaml` and backfill `source_id` citations into `harnesses/*/plugins.yaml`.
- Validate via `nix flake check` (`scripts/validate-registry.sh`, `yamllint`, `citena verify`) and confirm zero errors.
