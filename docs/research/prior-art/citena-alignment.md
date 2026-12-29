# Citena Ecosystem Alignment

How `agent-harness-specs` integrates with the shipped `citena`, `agent-skills-citena`, and `norma` repositories under a strict single-responsibility architecture.

## Shipped repository boundaries

| Repository | Sole responsibility | Explicitly out of scope |
| --- | --- | --- |
| `citena` (`github:nhooey/citena`) | Skill-agnostic nested-envelope citation anchoring, 4-state drift detection (`drift.strict: true` default), ancestry graphs, IR composition, locked synthesis (`synth.lock.yaml`), `14` offline Draft 2020-12 JSON Schemas (`packages.<system>.schemas`), and `clj-kondo.exports`. | Zero skill-specific or linter-specific logic. |
| `norma` (`github:nhooey/norma`) | Sole compiler of staged native linter and check configs, layered `norma.yaml` policy resolution against pinned `agent-harness-specs` registries, observed wiring audits (`norma audit-wiring`), thin stage execution (`norma run --stage <stage>`), `flakeModules.default`, and canonical v`1.0` `check-fragments.yaml` / `effective-enforcement.yaml` schemas + `packages.<system>.conformance-fixtures`. | Zero runtime dependency on `citena` or `agent-skills-citena`. |
| `agent-skills-citena` | Cited skill composition on `citena`, `frontier`/`standard`/`compact` model-tier projections (`SKILL.md` and `model-tiers/{standard,compact}.md`), `handbook.md`/`rationale.md`/`provenance.yaml`, ablation verification, emitting `norma`-v`1.0` `check-fragments.yaml` (`passthru.checkFragments`), and consuming `norma`'s `effective-enforcement.yaml` fail-closed. | No native linter config emitters or hook-trigger generators. |
| `agent-harness-specs` | Declarative, data-only specification registry (`packages.<system>.registry`, `packages.<system>.schemas`) mapping canonical tools, lifecycle events, discovery scopes, plugin surfaces, permissions/sandboxes, observability, traits, and fallback ladders per harness. | Zero runtime adapters, linter composers, or policy engines. |
| `agent-plugin-adapters` | Executable cross-harness hook and plugin adapters consuming `agent-harness-specs` mappings and dispatching thin runtime checks. | Does not author lint rules or provenance graphs. |

## Runtime packaging and wire contracts

- **`citena` native CLI and offline schemas:** `citena` ships as a Clojure core packaged as a native GraalVM binary by default (`packages.<system>.default` → `citena-graal`, with `citena-leyden` fallback on `x86_64-darwin`) alongside `packages.<system>.schemas` (Draft 2020-12 schemas with `#/$defs/` and zero remote `$id`).
- **Unified `citena/` project layout:** `citena` loads `citena/citena.yaml`, `citena/sources.yaml`, `citena/watch.yaml`, and optional `citena/snapshots/` uniformly through `citena.shell.fs/load-project-dir`, honoring `drift.strict: true` across `citena.api`, `citena.drift`, and `citena.cli`.
- **Skill-to-policy wire contract (`norma` v`1.0`):** `agent-skills-citena` and `agent-skills-nix` emit canonical `check-fragments.yaml` (`schema_version: "1.0"`, `checks[]`) via `passthru.checkFragments`, and `norma` resolves layered `norma.yaml` policies against `agent-harness-specs` (`packages.<system>.registry` + `canonical/index.yaml`) to emit `.norma/` native configs and objective `effective-enforcement.yaml` facts.
- **Fail-closed enforcement feedback:** `agent-skills-citena` validates `effective-enforcement.yaml` strictly against `norma`'s v`1.0` schema and compresses a skill rule to `:cue` or `omit` only when `wiring_status == "verified"`, `highest_strength == "deterministic"`, `fail_policy == "fail_closed"`, and `enforced_buckets` includes an active deterministic gate (`in_loop`, `local_vcs`, or `nix_check`).

## How `agent-harness-specs` consumes `citena`

- **Isolated development input:** `dev/flake.nix` consumes public `github:nhooey/citena` inside the `dev` partition (`flake-parts` `partitions.dev`) so root consumers pinning `packages.<system>.registry` or `packages.<system>.schemas` inherit zero `citena` or JVM/Graal closure weight.
- **Offline schema and graph verification:** [`scripts/registry/validate.clj`](../../../scripts/registry/validate.clj) validates [`citena/citena.yaml`](../../../citena/citena.yaml), [`citena/sources.yaml`](../../../citena/sources.yaml), [`citena/watch.yaml`](../../../citena/watch.yaml), extracted claim/provenance citations, and `experiments/*/*/results.yaml` ledgers against `citena`'s exported JSON Schemas, then runs `citena verify --public-only --graph-only --format json` (asserting `strict: true`, `passed: true`, zero policy findings, zero unused witnesses, and zero watch gaps).
- **Public-only provenance policy:** [`citena/citena.yaml`](../../../citena/citena.yaml) enforces `policy.require_public: true` and `policy.forbid_unused_witnesses: true`, keeping every witness restricted to public `git_file`, `web_doc`, `local_cli`, and `experiment` kinds.

## Architectural stance on hooks

Agent hooks never own or duplicate lint rules—thin hooks dispatch to `norma run --stage <stage>` or compiled native configs, while capability facts and fallback ladders remain declarative in `agent-harness-specs`.
Separating citation anchoring (`citena`), cited skill composition (`agent-skills-citena`), check-policy compilation (`norma`), harness capability facts (`agent-harness-specs`), and runtime adapters (`agent-plugin-adapters`) keeps every repository small, testable, and independently consumable.
