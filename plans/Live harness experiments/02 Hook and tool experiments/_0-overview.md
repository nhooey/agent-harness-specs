---
state: proposed
needs:
  - tool-and-pretooluse-probes
  - lifecycle-boundary-probes
---

# Hook and tool experiments

## Observed state

Eight declarative clean-room experiments under `experiments/tools/native-tool-payloads/` and `experiments/lifecycle/{pre-tool-use-block-mutate,post-tool-use-visibility,hook-crash-fail-policy,session-start-injection,stop-veto-single-shot,per-llm-call-boundary,slash-command-and-compaction}/` have confirmed `results.yaml` ledgers and `sources.yaml` `citena.ExperimentWitness` entries across `antigravity-cli` (`1.6.4`), `codex` (`0.180.0`), `opencode` (`2.5.1`), and zero-LLM `claude-code` (`2.1.358`) hooks.
Live probes empirically confirmed that `antigravity-cli` `1.6.4` delivers raw shell stdout in `PostToolUse` `result` and applies read-modify-write `overwriteResult`, resolving the contradiction with the stale bundled `agy-customizations` reference.
Single-turn LLM probes for `claude-code` remain pending live API credentials.

## Non-goals

- Discovery/symlink and plugin-manifest tests belong to [03 Discovery and plugin experiments](../03%20Discovery%20and%20plugin%20experiments/_0-overview.md).
- Permission bypass boundaries, OTel capture, and on-disk transcript inspection belong to [04 Enforcement and transcript experiments](../04%20Enforcement%20and%20transcript%20experiments/_0-overview.md).
- Writing production hook adapters belongs to `agent-plugin-adapters`.

## Rabbit holes

> [!WARNING]
> Do not let a `Stop` veto probe trigger an infinite continuation loop; every `Stop` hook fixture must enforce a hard counter (`max_vetoes: 1`) stored in the temp workspace so the session terminates deterministically after proving a single veto.

- Do not assume identical hook payload shapes across harnesses; capture raw hook stdin JSON verbatim into temp marker files and assert exact field paths (`tool_name`/`tool_input` in Claude Code vs. nested `toolCall.name`/`toolCall.args` in Antigravity CLI).

## Subsystem contract

`02 Hook and tool experiments` splits per-tool interception probes (`PreToolUse`/`PostToolUse` wire payloads, argument mutation, blind vs. read-modify-write outputs) from broader lifecycle boundary probes (`SessionStart`, `Stop` veto, `PreInvocation`/`PostInvocation`, slash commands, and compaction hooks) across flat two-level directories (`experiments/tools/<id>/`, `experiments/lifecycle/<id>/`) so each probe targets one narrow claim in `harnesses/*/tools.yaml` and `harnesses/*/lifecycle.yaml`.

## Desired state

- Two-level declarative `tmux` experiments under `experiments/tools/<id>/` and `experiments/lifecycle/<id>/` verify tool payload shapes, `PreToolUse` block/ask/force_ask/mutate behavior, `PostToolUse` output visibility, fail-open/closed hook handling, `SessionStart` injection, and `Stop` veto semantics across supported harnesses.
- Every experiment records a schema-valid `results.yaml` observation ledger, registers a `citena.ExperimentWitness` (`kind: "experiment"`) in repo-root `sources.yaml`, and backfills matching `source_id` citations into `harnesses/*/tools.yaml` and `harnesses/*/lifecycle.yaml`.

### Check

- `check-jsonschema --schemafile schemas/experiment-spec.schema.json experiments/tools/*/spec.yaml experiments/lifecycle/*/spec.yaml`, `check-jsonschema --schemafile <citena-schemas>/ledger.schema.json experiments/tools/*/results.yaml experiments/lifecycle/*/results.yaml`, and pass-2 `.details` validation against `schemas/experiment-details.schema.json` all exit `0`.
- Every `citena.ExperimentWitness` referenced from `harnesses/*/tools.yaml` and `harnesses/*/lifecycle.yaml` resolves in `sources.yaml` to an existing `experiments/tools/<id>/spec.yaml` or `experiments/lifecycle/<id>/spec.yaml` with a confirmed or explicitly recorded ledger entry, and `nix flake check` exits `0`.
