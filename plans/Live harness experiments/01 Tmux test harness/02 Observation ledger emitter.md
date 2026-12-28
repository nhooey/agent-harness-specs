---
state: implemented
observed-commit: fd64a19
needs:
  - isolated-harness-runner
touches:
  - experiments/runner/ledger.clj
  - experiments/runner/cli.clj
---

# Observation ledger emitter

## Observed state

`citena`'s exported `ledger.schema.json`, `schemas/experiment-spec.schema.json`, and `schemas/experiment-details.schema.json` define the declarative observation ledger, harness `details`, and experiment formats, while no pure evaluator or YAML 1.2 emitter exists to turn captured `tmux` probe artifacts into version-stamped `results.yaml` entries.

## Desired state

- `experiments/runner/ledger.clj` provides pure functional assertion evaluation and deterministic YAML 1.2 emission (converting `cheshire` JSON → YAML 1.2 via `yq-go`, explicitly avoiding Babashka's SnakeYAML 1.1 `clj-yaml`, with strict YAML 1.2 syntax enforced by `yamllint` and `citena`):
  - **3-state canary classification & `release_range` gating:** evaluates declarative assertions from `spec.yaml` (file existence, JSON/YAML path predicates, SQLite query outputs, pane regex matches, hook event logs) into `confirmed` (claim holds), `changed` (harness ran cleanly within applicable `release_range` and behaved differently — signaling spec drift or retired upstream workaround), or `inconclusive` (binary missing, auth unavailable, timeout, runner error, or running `harness_version` outside the assertion's target `release_range`, emitting `reasons: [{audience: maintainer, text: "version_out_of_range: ..."}]` rather than tripping a false `changed` canary).
  - **Versioned ledger merge (`citena` `ledger.schema.json` root shape):** emits `{schema_version: 1, ledger_id?, description?, entries: [...]}` into `experiments/<domain>/<id>/results.yaml` in deterministic key order, upserting `(harness, harness_version)` `citena.ObservationEntry` rows with required `observed_at` (ISO-8601 string), `outcome`, and `artifact_hashes`, plus optional `id`, `subject`, `max_age_days`, `reasons` (`[{audience, text}]`), `release_range` (`since`, `changed_in`, `differs_in`, `fails_in`), `witness_ids`, and typed `details` (`harness`, `harness_version`, `tier`, `canary_target`), preserving earlier verified release rows analogous to `xtdb-skills`'s `releases.edn`.
  - **Deterministic UTF-8 byte artifact hashing & privacy:** computes `artifact_hashes` strictly as UTF-8 normalized byte SHA-256 digests (`sha256:<lowercase-hex>`) over scrubbed captured hook payloads, pane outputs, or transcript excerpts (never claiming RFC 8785 JCS parity over Babashka `cheshire`), scrubbing volatile timestamps and host/temp filesystem paths so committed `results.yaml` files uphold `citena.privacy` and never leak host paths.
  - **Exit contract:** exits `0` when all selected experiments are `confirmed`, `1` when any experiment reports `changed` (canary tripped), and `2` when an experiment is `inconclusive` (distinct from offline verifiers such as `citena verify`, which run clockless by default or with `--as-of ISO`, reserve exit `2` strictly for usage/schema/I/O/containment errors, and exit `1` for drift, `changed`, expired, or `--strict`-escalated `inconclusive` ledgers).
- `experiments/runner/cli.clj` integrates `ledger.clj` with opt-in `--update-ledger` writes and default read-only verification mode.

## Transition

- Implement pure assertion evaluators (with `release_range` version gating), UTF-8 normalized byte SHA-256 hashing, path scrubbing, and deterministic YAML 1.2 ledger merge in `experiments/runner/ledger.clj` without `clj-yaml`.
- Wire `ledger.clj` into `experiments/runner/cli.clj` with `--update-ledger` (opt-in write) and default read-only verification mode.
- Validate emitted `results.yaml` outputs offline with `yamllint` and two-pass `check-jsonschema`: full envelope against `<citena-schemas>/ledger.schema.json` and each entry's `.details` subtree against `schemas/experiment-details.schema.json`.
