---
state: proposed
observed-commit: fd64a19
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

`agent-plugins-nix/scripts/harness-integration-test.sh` validates Nix-built fixture plugins headlessly, while `agent-harness-specs` has no standalone plugin experiment suite verifying packaging invariants (symlink-free plugin directories, root `hooks.json`, manifest discovery, and live plugin activation in `tmux`).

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
