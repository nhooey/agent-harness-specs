---
state: proposed
observed-commit: fd64a19
needs:
  - observation-ledger-emitter
  - Harness specification registry/permissions-and-sandboxing-goal
touches:
  - experiments/permissions-sandbox/
  - sources.yaml
  - harnesses/claude-code/permissions-sandbox.yaml
  - harnesses/antigravity-cli/permissions-sandbox.yaml
  - harnesses/opencode/permissions-sandbox.yaml
  - harnesses/codex/permissions-sandbox.yaml
---

# Permission and sandbox probes

## Observed state

Native permission bypass caveats (`permissions.deny` vs. compound shell commands), `PreToolUse` `force_ask` cache bypass, `BypassSandbox`, and Codex sandbox/hook-trust boundaries have no automated `tmux` probes or versioned `results.yaml` ledgers.

## Desired state

- Two-level standalone `tmux` experiments under `experiments/permissions-sandbox/<id>/` verify:
  - **File-deny vs. compound-shell bypass canary:** configures native file-read deny on `$TMP_WORKSPACE/secret-canary.txt` and tests direct read tool denial vs. compound shell bypass behavior.
  - **Interactive `force_ask` / approval prompt probe:** drives a live `tmux` session where a tool is pre-approved and a hook emits `force_ask` (or `ask`), capturing the `tmux` pane (`capture-pane -p -J -S -`) to confirm the interactive approval prompt appears.
  - **OS sandbox and escape-hatch probe:** verifies default sandboxed command containment vs. `BypassSandbox` (Antigravity CLI), `sandbox-runtime` `denyRead` limits (Claude Code), and Codex sandbox modes (`read-only` vs. `workspace-write`) against harmless `$TMP_WORKSPACE/secret-canary.txt` fixtures.
- Each experiment emits a version-stamped `results.yaml` ledger validated in two passes against `<citena-schemas>/ledger.schema.json` and `schemas/experiment-details.schema.json`, registers a `citena.ExperimentWitness` entry in repo-root `sources.yaml`, and backfills matching `source_id` citations into `harnesses/*/permissions-sandbox.yaml`.

## Transition

- Author `spec.yaml` and harmless canary fixtures under `experiments/permissions-sandbox/<id>/`.
- Run probes in isolated `tmux` servers across installed harnesses (`claude`, `agy`, `opencode`, `codex`) and emit `results.yaml` ledgers.
- Register `citena.ExperimentWitness` entries in `sources.yaml` and backfill `source_id` citations into `harnesses/*/permissions-sandbox.yaml`.
- Validate via `nix flake check` (`scripts/validate-registry.sh`, `yamllint`, `citena verify`) and confirm zero errors.
