---
state: approved
observed-commit: fd64a19
needs:
  - registry-layout-and-envelope
touches:
  - schemas/experiment-spec.schema.json
  - schemas/experiment-details.schema.json
  - sources.yaml
  - watch.yaml
---

# Citations and experiment ledger

## Observed state

Primary documentation URLs and verified harness versions appear only as prose links in [`docs/research/harnesses/lifecycle-events-and-hooks.md`](../../../docs/research/harnesses/lifecycle-events-and-hooks.md) and [`docs/research/harnesses/observability-and-transcripts.md`](../../../docs/research/harnesses/observability-and-transcripts.md).
No repo-root `sources.yaml` witness catalog, repo-root `watch.yaml` upstream watchlist, or harness-specific experiment spec and ledger-details schemas exist in the repository.

## Desired state

- `agent-harness-specs` consumes `citena`'s authoritative offline Draft 2020-12 schemas (`packages.<system>.schemas`, pinned via `flake.lock` and emitted with `#/$defs/`, `"$schema": "https://json-schema.org/draft/2020-12/schema"`, closed top-level maps `additionalProperties: false`, and zero remote `$id` URLs) directly via two-pass offline validation rather than maintaining parallel copies or hardcoded external `$ref` paths:
  - **`citations.schema.json` (`citena`):**
    - Root object `{schema_version: 1, citations: [citena.Citation]}`; each `citena.Citation` requires `["source_id", "mode"]` (`mode`: `transclude | cite | diverge`), with optional `path`, `container` (Phase 1 Markdown AST containers `heading_section`, `paragraph`, `list_item`, `blockquote`, `fenced_code`, `table`, and Phase 2 `tree-sitter` `code_form`), `span` (`ExactSpan` or `BorderSpan`, both requiring `match_mode` in `raw_markdown | rendered_text`), `hashes` (`file_sha256`, `quote_sha256`, and `dependentRequired`-coupled `container_exact_sha256` and `container_norm_sha256`, all `sha256:<lowercase-hex>`), `notes`, `release_range` (`since`, `changed_in`, `differs_in`, `fails_in`), and `verification_status`; raw line-number and `line_range` anchors are intentionally excluded.
    - Experiment citations reference a `citena.ExperimentWitness` (`kind: "experiment"`, required `witness_id`, `experiment_id`, `observed_at`) in repo-root `sources.yaml` via `source_id` (`citena.Citation` carries no `experiment_id` field).
    - Public repository restricts witnesses to the four public variants (`git_span`, `web_doc`, `local_cli`, `experiment`) from `citena`'s six-variant witness union, excluding private `local_file` paths in alignment with `citena.privacy`.
    - Domain schemas (`schemas/harness/*.schema.json`) enforce `verification_status` ↔ `citations` presence and cardinality matching `citena`: `verified` and `partial` require `citations` with `minItems: 1`; `unsupported` permits optional `citations` (recommended when explicit negative evidence exists); `unverified` forbids `citations`.
    - `scripts/validate-registry.sh` extracts claim-level `citations[]` from `harnesses/*/*.yaml` into a `{schema_version: 1, citations: [...]}` document validated against `<citena-schemas>/citations.schema.json` and runs `citena verify --sources sources.yaml --citations <extracted> --watch watch.yaml` (plus `--ledger` for observation ledgers, clockless by default or with deterministic `--as-of ISO`).
  - **`sources.schema.json` (`citena`):**
    - Root object `{schema_version: 1, sources: {<source_id>: {witness: <citena.Witness>, path?, container?, span?, hashes?, tags?, notes?}}, works?: {...}}` validating the single repo-root `sources.yaml` catalog with namespaced `source_id`s (`claude-code/*`, `antigravity-cli/*`, `opencode/*`, `codex/*`, `shared/*`).
    - Static JSON Schema checks validate path syntax and closed object shapes, while runtime `citena.shell.sources` enforces symlink containment (`Path.toRealPath()`) when resolving local `--source` checkouts.
  - **`watch.yaml`:** separate repo-root upstream watchlist loaded via `citena verify --watch watch.yaml` (because `citena`'s closed `sources.schema.json` does not include `watch`).
  - **`ledger.schema.json` (`citena`):**
    - Root object `{schema_version: 1, ledger_id?, description?, entries: [citena.ObservationEntry]}`; each entry requires `["observed_at", "outcome", "artifact_hashes"]` (`outcome`: `confirmed | changed | inconclusive`; `artifact_hashes`: map of `sha256:<lowercase-hex>`), with optional `id`, `subject`, `details` (open `{}` validated in pass 2 by `schemas/experiment-details.schema.json`), `max_age_days`, `reasons` (`[{audience, text}]` carrying `inconclusive` reasons), `release_range`, and `witness_ids`.
- `schemas/experiment-spec.schema.json` and `schemas/experiment-details.schema.json` (owned by `agent-harness-specs`, referencing `./common.schema.json` with zero remote `$id` fields) define the declarative experiment spec (`experiments/<domain>/<id>/spec.yaml`) and the typed harness `details` payload (`harness`, `harness_version`, `tier`, `canary_target`) validated in pass 2 against each row's `.details` subtree rather than `allOf`-wrapping `citena`'s closed `ledger.schema.json`.
- Repo-root `sources.yaml` and `watch.yaml` seed verified shared upstream witnesses (`git_span`, `web_doc`, `local_cli`) and upstream release watchlists for all four harnesses (`claude-code/*`, `antigravity-cli/*`, `opencode/*`, `codex/*`, `shared/*`).

## Transition

- Create `schemas/experiment-spec.schema.json` and `schemas/experiment-details.schema.json` referencing `./common.schema.json` (with zero remote `$id` fields) and align `scripts/validate-registry.sh` with the two-pass `citena` schema and `citena verify` contract.
- Author repo-root `sources.yaml` (using namespaced `source_id`s for `claude-code/*`, `antigravity-cli/*`, `opencode/*`, `codex/*`, and `shared/*` with `git_span`, `web_doc`, and `local_cli` witnesses) and repo-root `watch.yaml` from verified upstream docs, local CLI inspections, and [`docs/research/`](../../../docs/research/).
- Validate `sources.yaml` offline against `<citena-schemas>/sources.schema.json` using `check-jsonschema`, run `yamllint`, and verify `citena verify --sources sources.yaml --watch watch.yaml` exits `0`.
