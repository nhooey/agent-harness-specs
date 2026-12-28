---
state: implemented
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
---

# Cross-domain schema validation

## Observed state

Each domain plan validates its own canonical and per-harness YAML files against individual JSON Schemas, with no top-level manifest tying domains, schemas, and all four harness directories together or asserting full cross-file identifier integrity.

## Desired state

- `canonical/index.yaml` declares the authoritative registry manifest:
  - `schema_version: 1`
  - `traits`: `canonical/traits.yaml`, exported `canonical/traits.schema.json`, and Malli schema key `ahs/CanonicalTraits`.
  - `domains`: ordered definitions of all six cohesive domains (`tools`, `lifecycle`, `discovery`, `plugins`, `permissions-sandbox`, `observability`), each listing its canonical file path, harness leaf filename, exported `.schema.json` paths, and Malli schema keys.
  - `harnesses`: registered harness directory IDs (`claude-code`, `antigravity-cli`, `opencode`, `codex`).
- `:ahs/RegistryIndex` (`schemas/canonical.clj`, exported offline to `registry-index.schema.json`) validates `canonical/index.yaml` with `{:closed true}` and zero remote `$id`.
- Every cross-file invariant holds across the entire registry (enforced in `nix flake check` via `scripts/registry/validate.clj`, `scripts/registry/refs.clj`, `yamllint`, `test/registry_test.clj`, and `citena verify`):
  - Every registered harness directory contains `meta.yaml` and every domain file declared in `canonical/index.yaml`.
  - Every canonical event, tool, scope, plugin surface, enforcement surface, and observability/transcript element in `canonical/*.yaml` is accounted for in every harness's corresponding domain file.
  - Every `trait:*`, `tool.*`, `scope.*`, `perm.*`, `sandbox.*`, and lifecycle event ID referenced across domains resolves to a real canonical entry.
  - Every `verified` or `partial` claim carries `>= 1` citation, `unsupported` permits optional citations, and `unverified` forbids citations; extracted claim-level `citations[]` assemble into `{schema_version: 1, citations: [...]}` validated against `<citena-schemas>/citations.schema.json` (excluding private `local_file` paths and containing zero dangling `experiments/` references), and every `source_id` resolves in repo-root `sources.yaml` (validated against `<citena-schemas>/sources.schema.json`).
  - `citena verify --strict --format json --sources sources.yaml --citations <extracted> --watch watch.yaml` (clockless by default, or with deterministic `--as-of ISO`) verifies anchors, hashes, and drift per `citena`'s `(outcome, --strict) -> exit-code` contract (`0` fresh/ambient/non-strict, `1` drift/changed/expired/strict, `2` usage/schema/I/O/path-containment); when observation ledgers exist under `experiments/*/*/results.yaml`, pass 1 validates each ledger against `<citena-schemas>/ledger.schema.json` and pass 2 validates each entry's `.details` subtree against `:ahs/ExperimentDetails`.

## Transition

- Define `:ahs/RegistryIndex` in `schemas/canonical.clj` and export `registry-index.schema.json` via `schemas/core.clj`.
- Author `canonical/index.yaml` enumerating the shared trait registry, all six domains, their exported `.schema.json` paths and Malli schema keys, and all four harnesses (`claude-code`, `antigravity-cli`, `opencode`, `codex`).
- Run `nix flake check` (executing `bb -m registry.validate`, `bb -m registry-test`, `yamllint`, `citena verify --strict`, `plans check`, and `treefmt`) confirming zero dangling canonical IDs, witness IDs, or missing domain leaves.
- Fix any schema mismatches or missing cross-references uncovered by the audit.
