---
state: implemented
needs:
  - cross-domain-schema-validation
  - human-and-agent-reference-docs
---

# Views and validation

## Observed state

The repository root on `master` (`fd64a19`) contains the initial skeleton (`README.md`, `AGENTS.md`, `CLAUDE.md` symlink, MIT `LICENSE`) without a canonical registry index, cross-domain validation manifest, capability-trait rollup, or task-routed agent documentation for the populated registry.

## Non-goals

- Embedding a custom Rust, Babashka, or Python codegen/CLI package into this repository is deferred until Stage 3 programmatic consumers require packaged tooling.
- Adding harnesses beyond the initial four (`claude-code`, `antigravity-cli`, `opencode`, `codex`) such as Cursor, Gemini CLI, or Copilot CLI belongs to future additive plans after v1 schemas stabilize.

## Rabbit holes

> [!WARNING]
> Do not hand-maintain full duplicate prose matrices of every hook, tool, and path inside `README.md` or `AGENTS.md`; those documents are high-signal navigation pointers and summary capability rollups whose authoritative detail lives in `canonical/*.yaml` and `harnesses/*/*.yaml`.

- Do not rely on single-document schema validation alone for referential integrity; cross-file ID references (`canonical_id`, `trait:*`, `tool.*`, `scope.*`, `source_id`) must be verified explicitly via `scripts/registry/refs.clj` and `citena verify`.

## Subsystem contract

`08 Views and validation` separates the authoritative cross-domain manifest and referential-integrity validation across all four harnesses from the expanded Stage 1–2 human and agent reference documentation (`README.md`, `AGENTS.md`, `CLAUDE.md`) so the docs reflect a validated, multi-harness v1 schema.

## Desired state

- `canonical/index.yaml` enumerates all six cohesive specification domains (`tools`, `lifecycle`, `discovery`, `plugins`, `permissions-sandbox`, `observability`), their canonical files, harness leaf filenames, exported `.schema.json` paths and Malli schema keys, and all four active harnesses (`claude-code`, `antigravity-cli`, `opencode`, `codex`), validating against `:ahs/RegistryIndex` (`registry-index.schema.json`).
- Every file under `canonical/`, `harnesses/`, `sources.yaml`, and `watch.yaml` passes `nix flake check` (Malli schema validation, offline Draft 2020-12 schema export + metaschema check, `yamllint`, `citena verify`, pure `registry.refs/check-all`, and Babashka unit tests in `test/registry_test.clj`).
- `README.md`, `AGENTS.md`, and `CLAUDE.md` give human readers and coding agents low-token, task-routed access to every domain, validation command, and authoring invariant.

### Check

- `nix flake check` exits `0`, confirming `bb -m registry.validate`, `bb -m registry-test`, `yamllint`, `citena verify --strict`, `plans check`, and `treefmt` pass across all four harnesses (`claude-code`, `antigravity-cli`, `opencode`, `codex`).
- `rumdl` and `markdown-sentence-per-line` pass on `README.md`, `AGENTS.md`, `docs/**/*.md`, and `plans/**/*.md`.
