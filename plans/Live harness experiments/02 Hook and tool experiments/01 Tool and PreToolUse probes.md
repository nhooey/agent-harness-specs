---
state: proposed
observed-commit: fd64a19
needs:
  - observation-ledger-emitter
  - Harness specification registry/canonical-tools-goal
  - Harness specification registry/lifecycle-and-hooks-goal
touches:
  - experiments/tools/
  - experiments/lifecycle/pre-tool-use-block-mutate/
  - experiments/lifecycle/post-tool-use-visibility/
  - experiments/lifecycle/hook-crash-fail-policy/
  - sources.yaml
  - harnesses/claude-code/tools.yaml
  - harnesses/antigravity-cli/tools.yaml
  - harnesses/opencode/tools.yaml
  - harnesses/codex/tools.yaml
  - harnesses/claude-code/lifecycle.yaml
  - harnesses/antigravity-cli/lifecycle.yaml
  - harnesses/opencode/lifecycle.yaml
  - harnesses/codex/lifecycle.yaml
---

# Tool and PreToolUse probes

## Observed state

No automated `tmux` experiments exist to verify native tool payload schemas, `PreToolUse` interception verbs, `PostToolUse` output visibility, or hook error-handling behavior.

## Desired state

- Two-level standalone experiments under `experiments/tools/<id>/` and `experiments/lifecycle/{pre-tool-use-block-mutate,post-tool-use-visibility,hook-crash-fail-policy}/` verify:
  - **Native tool payload capture (`experiments/tools/*/`):** records exact native tool names and argument keys delivered to `PreToolUse` hooks (`tool_name`/`tool_input` vs. `toolCall.name`/`toolCall.args`) for shell and file-read calls across Claude Code, Antigravity CLI, OpenCode, and Codex.
  - **`PreToolUse` block and mutate (`experiments/lifecycle/pre-tool-use-block-mutate/`):** verifies deterministic blocking (exit `2` / JSON `deny` / JS `throw`) and input rewrite (`updatedInput` / shallow `overwrite` / `output.args`).
  - **`PostToolUse` output visibility canary (`experiments/lifecycle/post-tool-use-visibility/`):** tests whether `PostToolUse` receives the original tool stdout (read-modify-write) or operates blindly (`overwriteResult` in Antigravity CLI), acting as an upstream retirement canary if Antigravity adds output visibility.
  - **Hook crash fail-policy (`experiments/lifecycle/hook-crash-fail-policy/`):** verifies fail-open vs. fail-closed behavior when a user/workspace hook exits non-zero with malformed output.
- Each experiment ships standalone `spec.yaml`, tracked hook fixtures, and a version-stamped `results.yaml` ledger.
- Repo-root `sources.yaml` registers verified `citena.ExperimentWitness` entries (`kind: "experiment"`, `witness_id`, `experiment_id`, `observed_at`), and `harnesses/*/{tools,lifecycle}.yaml` backfill matching `source_id` citations on verified tool and hook claims.

## Transition

- Author `spec.yaml` and standalone hook fixtures under `experiments/tools/<id>/` and `experiments/lifecycle/{pre-tool-use-block-mutate,post-tool-use-visibility,hook-crash-fail-policy}/`.
- Run the probes against installed harnesses in isolated `tmux` servers (`--allow-llm` for single-turn tool calls) and record verified `results.yaml` ledgers.
- Register `citena.ExperimentWitness` entries in `sources.yaml` and backfill `source_id` citations into `harnesses/*/{tools,lifecycle}.yaml`.
- Validate via `nix flake check` (`scripts/validate-registry.sh`, `yamllint`, `citena verify --sources sources.yaml --citations <extracted> --watch watch.yaml --ledger ...`) and confirm zero errors.
