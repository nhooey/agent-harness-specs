---
state: in-progress
observed-commit: 5ac2086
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

Clean-room probes under `experiments/permissions-sandbox/{os-sandbox-boundaries,file-deny-and-force-ask}/` verify macOS Seatbelt OS sandbox boundaries (workspace write, deny-read, symlink denial, `.git` protection, `~/.ssh` blocking, and network isolation) on `codex` (`0.180.0`) and `antigravity-cli` (`1.6.4`), interactive `tmux` `PreToolUse` `force_ask` overriding `permissions.allow` on `antigravity-cli`, `codex execpolicy check` `forbidden` evaluation, and OpenCode (`2.5.1`) `read` file-deny vs. `shell` bypass behavior.
Live `single_turn_llm` permission and `sandbox-runtime` `denyRead` probes on `claude-code` remain pending Anthropic API credentials.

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
