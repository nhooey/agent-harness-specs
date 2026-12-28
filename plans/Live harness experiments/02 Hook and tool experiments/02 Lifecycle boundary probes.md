---
state: in-progress
observed-commit: 5ac2086
needs:
  - observation-ledger-emitter
  - Harness specification registry/lifecycle-and-hooks-goal
touches:
  - experiments/lifecycle/session-start-injection/
  - experiments/lifecycle/stop-veto-single-shot/
  - experiments/lifecycle/per-llm-call-boundary/
  - experiments/lifecycle/slash-command-and-compaction/
  - sources.yaml
  - harnesses/claude-code/lifecycle.yaml
  - harnesses/antigravity-cli/lifecycle.yaml
  - harnesses/opencode/lifecycle.yaml
  - harnesses/codex/lifecycle.yaml
---

# Lifecycle boundary probes

## Observed state

Four standalone experiments under `experiments/lifecycle/{session-start-injection,stop-veto-single-shot,per-llm-call-boundary,slash-command-and-compaction}/` run cleanly in isolated `tmux` rooms with confirmed `results.yaml` ledgers, `sources.yaml` witnesses, and backfilled citations in `harnesses/*/lifecycle.yaml`.
Live runs verified `SessionStart` metadata and context injection (`antigravity-cli` `1.6.4`, `codex` `0.180.0`, and zero-LLM `claude-code` `2.1.358`), single-shot counter-bounded `Stop` veto continuation (`antigravity-cli`, `codex`, and `opencode` `2.5.1` `experimental.idle` + `ctx.session.synthetic`), per-LLM-call vs. per-turn hook boundaries (`PreInvocation` `invocationNum` `0`/`1`, `PreModelRequest` vs. `UserPromptSubmit`, `session.context` vs. `session.prompt`), and slash-command/compaction boundaries (`claude-code` zero-LLM `UserPromptExpansion` and `PreCompact`, `opencode` `compaction` hook, and `antigravity-cli` strict-validator absence canary).
Single-turn LLM lifecycle probes for `claude-code` (`stop-veto-single-shot`, `PostCompact`, and model-visible `SessionStart` echo) remain pending live API credentials.

## Desired state

- Two-level standalone `tmux` experiments under `experiments/lifecycle/{session-start-injection,stop-veto-single-shot,per-llm-call-boundary,slash-command-and-compaction}/` verify:
  - **`SessionStart` startup firing and injection (`experiments/lifecycle/session-start-injection/`):** zero-LLM or startup-only probe verifying `SessionStart` execution, payload fields (`conversationId`, `rootConversationId`, `source`), and context injection markers.
  - **`Stop` veto single-shot canary (`experiments/lifecycle/stop-veto-single-shot/`):** fixture hook vetoing turn completion once (guarded by a temp counter file so no infinite loop occurs) to confirm `Stop` veto semantics in Claude Code and Antigravity CLI and observe-only async `session.idle` in OpenCode.
  - **Per-LLM-call vs. per-turn boundary (`experiments/lifecycle/per-llm-call-boundary/`):** verifies `PreInvocation` firing on `invocationNum: 0, 1` vs. `UserPromptSubmit` firing once per user prompt.
  - **Slash-command and compaction hook probes (`experiments/lifecycle/slash-command-and-compaction/`):** drives interactive slash commands and `/compact` inside `tmux` to verify `PreCompact`/`PostCompact` (Claude Code), `compaction` hook (OpenCode), and the absence canary on Antigravity CLI.
- Each experiment writes a schema-valid `results.yaml` ledger with 3-state canary outcomes, registers a `citena.ExperimentWitness` entry in repo-root `sources.yaml`, and backfills matching `source_id` citations into `harnesses/*/lifecycle.yaml`.

## Transition

- Author `spec.yaml` and standalone hook fixtures under `experiments/lifecycle/{session-start-injection,stop-veto-single-shot,per-llm-call-boundary,slash-command-and-compaction}/`.
- Run the startup (`zero_llm`) and interactive (`--allow-llm`) probes in isolated `tmux` servers and emit `results.yaml` ledgers.
- Register `citena.ExperimentWitness` entries in `sources.yaml` and backfill `source_id` citations into `harnesses/*/lifecycle.yaml`.
- Validate via `nix flake check` (`scripts/validate-registry.sh`, `yamllint`, `citena verify`) and confirm zero errors.
