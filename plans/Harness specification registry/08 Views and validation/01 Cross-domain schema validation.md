---
state: approved
observed-commit: fd64a19
needs:
  - foundation-goal
  - canonical-tools-goal
  - lifecycle-and-hooks-goal
  - discovery-and-config-goal
  - plugin-capabilities-goal
  - permissions-and-sandboxing-goal
  - observability-and-transcripts-goal
touches:
  - canonical/index.yaml
  - schemas/registry-index.schema.json
---

# Cross-domain schema validation

## Observed state

Each domain plan validates its own canonical and per-harness YAML files against individual JSON Schemas, with no top-level manifest tying domains, schemas, and all four harness directories together or asserting full cross-file identifier integrity.

## Desired state

- `canonical/index.yaml` declares the authoritative registry manifest:
  - `schema_version: 1`
  - `domains`: ordered definitions of all six cohesive domains (`tools`, `lifecycle`, `discovery`, `plugins`, `permissions-sandbox`, `observability`), each listing its canonical file path, harness leaf filename, canonical schema path, and harness schema path.
  - `shared_registries`: `canonical/traits.yaml` and `schemas/canonical/traits.schema.json`.
  - `harnesses`: registered harness directory IDs (`claude-code`, `antigravity-cli`, `opencode`, `codex`).
- `schemas/registry-index.schema.json` validates `canonical/index.yaml` offline with `additionalProperties: false` and no remote `$id`.
- Every cross-file invariant holds across the entire registry (enforced in `nix flake check` via `scripts/validate-registry.sh`, `scripts/check-refs.jq`, `yamllint`, and `citena verify`):
  - Every registered harness directory contains `meta.yaml` and every domain file declared in `canonical/index.yaml`.
  - Every canonical event, tool, scope, plugin surface, enforcement surface, and observability/transcript element in `canonical/*.yaml` is accounted for in every harness's corresponding domain file.
  - Every `trait:*`, `tool.*`, `scope.*`, `perm.*`, `sandbox.*`, and lifecycle event ID referenced across domains resolves to a real canonical entry.
  - Every `verified` or `partial` claim carries `>= 1` citation, `unsupported` permits optional citations, and `unverified` forbids citations; extracted claim-level `citations[]` assemble into `{schema_version: 1, citations: [...]}` validated against `<citena-schemas>/citations.schema.json` (excluding private `local_file` paths and containing zero dangling `experiments/` references), and every `source_id` resolves in repo-root `sources.yaml` (validated against `<citena-schemas>/sources.schema.json`).
  - `citena verify --sources sources.yaml --citations <extracted> --watch watch.yaml` (clockless by default, or with deterministic `--as-of ISO`) verifies anchors, hashes, and drift per `citena`'s `(outcome, --strict) -> exit-code` contract (`0` fresh/ambient/non-strict, `1` drift/changed/expired/strict, `2` usage/schema/I/O/path-containment); when observation ledgers exist under `experiments/*/*/results.yaml`, pass 1 validates each ledger against `<citena-schemas>/ledger.schema.json` and pass 2 validates each entry's `.details` subtree against `schemas/experiment-details.schema.json`.

## Transition

- Create `schemas/registry-index.schema.json` referencing `./common.schema.json`.
- Author `canonical/index.yaml` enumerating the shared trait registry, all six domains, their schema pairs, and all four harnesses (`claude-code`, `antigravity-cli`, `opencode`, `codex`).
- Run `nix flake check` (executing `scripts/validate-registry.sh`, `yamllint`, `scripts/check-refs.jq`, `citena verify --sources sources.yaml --citations <extracted> --watch watch.yaml`, `plans check`, and `treefmt`) confirming zero dangling canonical IDs, witness IDs, or missing domain leaves.
- Fix any schema mismatches or missing cross-references uncovered by the audit.
