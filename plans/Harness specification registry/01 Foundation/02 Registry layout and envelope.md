---
state: approved
observed-commit: fd64a19
needs:
  - nix-devshell-and-checks
touches:
  - schemas/common.schema.json
  - schemas/harness/meta.schema.json
  - harnesses/claude-code/meta.yaml
  - harnesses/antigravity-cli/meta.yaml
  - harnesses/opencode/meta.yaml
  - harnesses/codex/meta.yaml
---

# Registry layout and envelope

## Observed state

Verified harness version tables and upstream source links live only in Markdown prose inside [`docs/research/harnesses/observability-and-transcripts.md`](../../../docs/research/harnesses/observability-and-transcripts.md) and [`docs/research/harnesses/lifecycle-events-and-hooks.md`](../../../docs/research/harnesses/lifecycle-events-and-hooks.md), with no verified audit yet for `codex`.
No `schemas/` or `harnesses/` files exist.

## Desired state

- `schemas/common.schema.json` provides offline JSON Schema 2020-12 `$defs` (with no remote `$id`) covering:
  - `schema_version` (`const: 1`)
  - `harness_id` (`^[a-z0-9]+(-[a-z0-9]+)*$`)
  - `canonical_id` (dot-delimited lowercase hierarchy `^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)*$`)
  - `trait_id` (colon-prefixed capability trait identifier `^trait:[a-z][a-z0-9_]*$`)
  - `iso8601` and `uri`: JSON Schema Draft 2020-12 `format` annotations paired with explicit regex `pattern` assertions (`^\d{4}-\d{2}-\d{2}(?:T\d{2}:\d{2}:\d{2}(?:\.\d+)?(?:Z|[+-]\d{2}:\d{2}))?$` and `^https?://\S+$`) so validators enforce syntax without relying on `format` assertion mode
  - `verification_status` (`verified`, `partial`, `unverified`, `unsupported` — matching `citena`'s canonical 4-state enum)
  - `stability` (`stable`, `experimental`, `deprecated`, `removed`), optional `deprecated_in` (version string), and optional `feature_flag` (flag identifier string) to model multi-version coexistence (such as OpenCode V1/V2 and Codex feature-flagged surfaces)
  - `nav_link` (`label`, `url`, `kind`: `homepage`, `official_docs`, `source_code`, `changelog`, `upstream_oracle` — lightweight human navigation pointers for `meta.yaml`, distinct from repo-root `sources.yaml` `citena` witnesses)
  - `gap` (`code`, `severity`: `blocking`, `degraded`, `informational`, `summary`, optional `workaround`)
  - `verification_override` (optional per-domain `verified_local_version`, `verified_docs_version`, `verified_at`, and `source_ids` referencing repo-root `sources.yaml`)
- `schemas/harness/meta.schema.json` enforces strict `additionalProperties: false` for per-harness metadata files, recording both `verified_local_version` (installed CLI binary version) and `verified_docs_version` (upstream documentation/release version) alongside `verified_at`.
- `harnesses/claude-code/meta.yaml`, `harnesses/antigravity-cli/meta.yaml`, `harnesses/opencode/meta.yaml`, and `harnesses/codex/meta.yaml` record each harness's identity, CLI binary, upstream repository/docs/changelog navigation links, `verified_local_version`, `verified_docs_version`, `verified_at`, and execution architecture summary.

## Transition

- Create `schemas/common.schema.json` with shared JSON Schema 2020-12 `$defs` (including `trait_id`, `stability`/`deprecated_in`/`feature_flag`, `pattern`-backed ISO-8601/URI types, and `verification_override.source_ids`) and zero remote `$id` fields.
- Create `schemas/harness/meta.schema.json` referencing `../common.schema.json` and requiring `verified_local_version`, `verified_docs_version`, and `verified_at`.
- Inspect local `claude`, `agy`, `opencode`, and `codex` versions and upstream documentation, then populate `harnesses/{claude-code,antigravity-cli,opencode,codex}/meta.yaml`.
- Validate all four `meta.yaml` files offline with `check-jsonschema` from both repository root and subdirectories (confirming relative `$ref: "../common.schema.json"` resolution works from every working directory) and confirm `yamllint` passes.
