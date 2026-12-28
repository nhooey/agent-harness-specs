---
state: implemented
needs:
  - nix-devshell-and-checks
  - registry-layout-and-envelope
  - capability-traits-and-fallback-model
  - citations-and-experiment-ledger
---

# Foundation

## Observed state

No `flake.nix`, `canonical/`, `harnesses/`, `schemas/`, `sources.yaml`, or `watch.yaml` exist in the repository.
Provenance metadata (`verified_version`, upstream documentation URLs, and `Unverified` qualifiers) appears only as prose in [`docs/research/harnesses/observability-and-transcripts.md`](../../../docs/research/harnesses/observability-and-transcripts.md) and [`docs/research/harnesses/lifecycle-events-and-hooks.md`](../../../docs/research/harnesses/lifecycle-events-and-hooks.md).

## Non-goals

- Domain-specific taxonomies and harness mappings belong to sibling domain plans (`02 Canonical tools` through `07 Observability and transcripts`).
- Cross-file referential integrity manifests and expanded human/agent reference views belong to [08 Views and validation](../08%20Views%20and%20validation/_0-overview.md).
- Runtime adapter code, CLI compilers, and code generators remain out of scope; `flake.nix` in this domain provisions only an offline devshell and validation checks (`checks.${system}`).

## Rabbit holes

> [!WARNING]
> Omit top-level `$id` URLs from every JSON Schema file under `schemas/` so offline validators such as `check-jsonschema` never attempt network fetches inside sandboxed builds.

- Do not invent a bespoke schema language or embed prose paragraphs inside enum values; keep shared primitives minimal and composable via JSON Schema `$defs`.
- Do not allow silent absence to mean "unsupported"; require explicit structured `verification_status` (`verified`, `partial`, `unverified`, `unsupported`) with `minItems: 1` citations on `verified` and `partial`, optional citations (recommended when explicit negative evidence exists) on `unsupported`, and zero citations on `unverified`.
- Do not embed multi-line validation scripts inline inside `flake.nix`; keep `.rumdl.toml`, `.yamllint.yaml`, `bb.edn`, `scripts/registry/validate.clj`, `scripts/registry/refs.clj`, `scripts/export_schemas.clj`, `scripts/check_sentence_per_line.clj`, and `test/registry_test.clj` as standalone tracked files.

## Subsystem contract

`01 Foundation` splits into four orthogonal deliverables so the offline Nix validation toolchain lands first, shared JSON Schema primitives and four-harness provenance stabilize next, and the cross-domain trait/fallback vocabulary and repo-root citation/experiment-ledger contracts build cleanly on top.

## Desired state

- `flake.nix`, `flake.lock`, `.envrc`, `.gitignore`, `.rumdl.toml`, `.yamllint.yaml`, `bb.edn`, `scripts/registry/validate.clj`, `scripts/registry/refs.clj`, `scripts/export_schemas.clj`, `scripts/check_sentence_per_line.clj`, and `test/registry_test.clj` provide an offline devshell, exported JSON Schemas (`packages.<system>.schemas`), and `checks.${system}` pinning `citena` (`packages.<system>.schemas`, `packages.<system>.citena`, and Malli jars) and all validation tools with zero runtime adapter code.
- `schemas/common.clj`, `schemas/canonical.clj`, `schemas/harness.clj`, and `schemas/core.clj` define reusable Malli primitives and closed record schemas for schema versioning, canonical identifiers, `trait_id`, `verification_status`, stability/deprecation metadata, navigation links, structured fidelity gaps, and offline Draft 2020-12 export (`packages.<system>.schemas`).
- `harnesses/{claude-code,antigravity-cli,opencode,codex}/meta.yaml` record each harness's canonical ID, display name, binary name, `verified_local_version`, `verified_docs_version`, `verified_at`, and primary navigation links, validating against `:ahs/HarnessMeta` (`harness/meta.schema.json`).
- `canonical/traits.yaml` defines the closed vocabulary of portable baseline capabilities (bound to `canonical/lifecycle.yaml` IDs), optional capability traits (`trait:*`), and fallback-ladder target layers (linked to `canonical/permissions-sandbox.yaml` `perm.*`/`sandbox.*` IDs), validating against `:ahs/CanonicalTraits` (`canonical/traits.schema.json`).
- Repo-root `sources.yaml` and `watch.yaml`, together with `:ahs/ExperimentSpec` and `:ahs/ExperimentDetails` (`experiment-spec.schema.json`, `experiment-details.schema.json`), wire claim-level citations (`git_span`, `web_doc`, `local_cli`, `experiment`), upstream watchlists, and experiment specs/ledger `details` directly onto `citena`'s authoritative exported schemas (`citations.schema.json`, `sources.schema.json`, `ledger.schema.json`).

### Check

- `nix flake check` exits `0` offline, validating `harnesses/*/meta.yaml`, `canonical/traits.yaml`, `sources.yaml`, exported Draft 2020-12 metaschemas, strict YAML 1.2 compliance via `yamllint`, pure unit tests (`test/registry_test.clj`), `citena verify`, `plans check`, and `treefmt`.
- `nix build --no-link .#schemas` exports all 18 Draft 2020-12 `.schema.json` files with `#/$defs/` and zero remote `$id` URLs.
