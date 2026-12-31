# ADR 0001: Harness specification registry architecture

- **Status:** Accepted (implemented)
- **Archived plan:** `plans/Harness specification registry/`

## Context

Coding-agent harnesses expose overlapping tool, lifecycle, discovery, plugin, enforcement, and observability surfaces under incompatible proprietary names and wire protocols.
Code-first hook libraries bury those mappings inside adapters, and observe-only telemetry registries omit synchronous interception semantics.
`agent-harness-specs` provides a declarative, data-only specification registry that humans, coding agents, and downstream compilers (`norma`, `agent-skills-citena`, `agent-plugins-nix`, `agent-skills-nix`, `agent-plugin-adapters`) consume without duplicating prose matrices or embedding runtime adapter code.

## Decisions

### 1. Per-harness domain leaves and centralized `citena/` witness catalog

Store canonical, vendor-neutral vocabularies under `canonical/` (`index.yaml`, `traits.yaml`, and six domain files: `tools.yaml`, `lifecycle.yaml`, `discovery.yaml`, `plugins.yaml`, `permissions-sandbox.yaml`, `observability.yaml`).
Store per-harness facts under `harnesses/<harness>/` with `meta.yaml` plus one YAML file per domain.
Centralize witness metadata and upstream watchlists in `citena/citena.yaml`, `citena/sources.yaml` (namespaced `source_id`s such as `claude-code/*`, `antigravity-cli/*`, `opencode/*`, `codex/*`, `grok-build/*`, `shared/*`), and `citena/watch.yaml`.

Rejected alternatives:

- **Single monolithic `harnesses/<harness>.yaml`:** serializes unrelated domain edits and forces readers to load every domain when querying one.
- **Combining live telemetry with permissions:** couples security-boundary and fallback-ladder edits to telemetry and transcript churn.
- **Per-harness `sources.yaml`:** causes `source_id` collisions across shared upstreams and diverges from `citena`'s single-catalog schema.

### 2. Strict YAML 1.2 Core Schema with Malli and offline Draft 2020-12 JSON Schema export

Author specifications in strict YAML 1.2 Core Schema (explicit `true`/`false` booleans, zero anchors, aliases, merge keys, or duplicate mapping keys), enforced by `yamllint` and a structural `yq` guard.
Define authoritative closed Malli schemas (`{:closed true}`) in `schemas/*.clj`, validating `verification_status` ↔ `citations` invariants directly in Babashka and exporting 18 self-contained Draft 2020-12 `.schema.json` files (`#/$defs/`, zero remote `$id`) via `scripts/export_schemas.clj` and `packages.<system>.schemas`.

Rejected alternatives:

- **TOML:** lacks a native `null` value for modeling unsupported capabilities and grows verbose under deep nesting.
- **JSON / JSONC:** plain JSON forbids inline rationale comments, and JSONC lacks universal offline validator support.
- **CUE / Nickel / Dhall:** adds bespoke toolchain prerequisites for human, agent, and polyglot downstream consumers.

### 3. Declarative data-only flake with compiled `dist/registry.json`

Provide a minimal `flake-parts` flake (`flake.nix`, partitioned `dev/flake.nix`) exposing `packages.<system>.registry`, `packages.<system>.registry-json`, `packages.<system>.schemas`, offline `checks.<system>`, and a `numtide/devshell` environment pinning `citena`, `declarative-plans`, `document-skills`, `babashka`, `check-jsonschema`, `yq-go`, `yamllint`, `rumdl`, `sqlite`, and `tmux` with zero runtime adapter code.
Commit `dist/registry.json` as the IFD-free compiled JSON projection of `canonical/`, `harnesses/`, and `experiments/*/*/results.yaml`.
Package tracked `dist/registry.json` directly in `packages.<system>.registry-json` while `checks.<system>.registry-json-drift` regenerates it via `scripts/export_registry.clj` and asserts byte-for-byte parity.
Run `markdown-sentence-per-line` directly from `inputs.document-skills` inside `treefmt` without local alert-filtering wrappers.

Rejected alternatives:

- **Flake-less repository relying on ambient `PATH`:** leaves `citena`, `check-jsonschema`, `yq-go`, `yamllint`, and `rumdl` unpinned and uncached.
- **Embedding runtime adapters or code generators:** blurs the boundary with `agent-plugin-adapters` and downstream consumers.
- **Adopting OpenTelemetry Weaver directly:** hardwired to observe-only telemetry signals and unable to model synchronous interception verbs, plugin manifests, or transcript schemas.

### 4. Initial four-harness schema exercise and additive expansion

Exercise the initial six-domain schema design across `claude-code`, `antigravity-cli`, `opencode`, and `codex` upfront so distinct shapes (TOML config, `$CODEX_HOME`, combined edit tools, feature-flag gates, rollout-to-SQLite transcripts) stabilized before freezing v1 schemas.
Additional harnesses (such as `grok-build`) join additively through the same `harnesses/<harness>/` layout and `canonical/index.yaml`.

### 5. Claim-level citations and separation from live experiment execution

Require `citations` (`minItems: 1`) on `verified` and `partial` claims, allow optional negative-evidence citations on `unsupported` claims, and forbid citations on `unverified` claims.
Keep static specification authoring on public `vcs_file`, `web_doc`, and `local_cli` witnesses while `plans/Live harness experiments/` drives out-of-band `tmux` probes and backfills `experiment` witnesses from `experiments/<domain>/<id>/results.yaml`.

## Consequences

- Downstream consumers read `packages.<system>.registry` or `dist/registry.json` without booting `babashka` or `yq-go` or invoking IFD.
- Every canonical identifier is mapped or explicitly marked `unsupported`/`unverified` in every harness leaf and checked offline by `nix flake check`.
- Host-specific paths and private `local_file` witnesses are rejected structurally by validation checks.
