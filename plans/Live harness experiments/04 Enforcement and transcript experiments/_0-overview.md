---
state: in-progress
needs:
  - permission-and-sandbox-probes
  - observability-and-transcript-probes
---

# Enforcement and transcript experiments

## Observed state

Enforcement bypass boundaries (compound shell commands bypassing file `permissions.deny`), interactive permission prompts (`force_ask`, `BypassSandbox`), OTel event emission, on-disk transcript omissions (`<skills>` and `<user_rules>` in Antigravity CLI), and post-compaction skill survival were verified manually in [`docs/research/harnesses/observability-and-transcripts.md`](../../../docs/research/harnesses/observability-and-transcripts.md) with no automated `tmux` probes or versioned `results.yaml` ledgers.

## Non-goals

- Hook interception wire formats belong to [02 Hook and tool experiments](../02%20Hook%20and%20tool%20experiments/_0-overview.md).
- Building an offline SQLite skill-attribution indexer or OTel collector stack is external to this repository (experiments use a lightweight local loopback sink or file exporter only).

## Rabbit holes

> [!WARNING]
> Do not execute destructive shell commands inside permission-bypass probes; always target a harmless canary sentinel file inside the isolated temp workspace (such as `$TMP_WORKSPACE/secret-canary.txt`) so a confirmed bypass reads only synthetic test data.

- Do not assume a single transcript filename holds complete output; inspect every transcript file and SQLite database produced inside the isolated temp `$HOME`/`$XDG_DATA_HOME`/`$CODEX_HOME` so truncation variants (`transcript.jsonl` vs. `transcript_full.jsonl`) are distinguished explicitly.

## Subsystem contract

`04 Enforcement and transcript experiments` splits permission/sandbox enforcement probes (`experiments/permissions-sandbox/`) from live observability, disk transcript, and `/compact` retention probes (`experiments/observability/`) so compliance compilers and observability snapshotters both get 3-state canary ledgers aligned 1-to-1 with Domains `06` and `07`.

## Desired state

- Two-level declarative `tmux` experiments under `experiments/permissions-sandbox/<id>/` and `experiments/observability/<id>/` verify permission deny/bypass boundaries, interactive approval prompts, OS sandbox limits, OTel/CLI-log/`statusLine` output, on-disk transcript persistence (JSONL and SQLite V2), symlink realpath recording, and `/compact` skill retention.
- Every experiment records a schema-valid `results.yaml` ledger, registers a `citena.ExperimentWitness` entry in repo-root `sources.yaml`, and backfills matching `source_id` citations into `harnesses/*/permissions-sandbox.yaml` and `harnesses/*/observability.yaml`.

### Check

- `check-jsonschema --schemafile schemas/experiment-spec.schema.json experiments/permissions-sandbox/*/spec.yaml experiments/observability/*/spec.yaml`, `check-jsonschema --schemafile <citena-schemas>/ledger.schema.json experiments/permissions-sandbox/*/results.yaml experiments/observability/*/results.yaml`, pass-2 `.details` validation against `schemas/experiment-details.schema.json`, and `nix flake check` all exit `0`.
- Every workaround canary (such as Antigravity CLI omitting `<skills>`/`<user_rules>` from `transcript_full.jsonl`) reports an explicit 3-state outcome (`confirmed`, `changed`, or `inconclusive`).
