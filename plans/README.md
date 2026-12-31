# Project plans

This directory holds version-controlled declarative plan graphs under `plans/<plan>/`.
Each plan organizes work by domain rather than by task kind, keeping observed reality, timeless desired invariants, and concrete transition steps inside each node.

## Active plans

| Plan | Ownership boundary |
| --- | --- |
| [Live harness experiments](Live%20harness%20experiments/_0-overview.md) | Out-of-band `tmux`-driven integration test harness, isolated temp-home/workspace fixtures, domain probe suites, 3-state canary observation ledgers (`experiments/<domain>/<id>/results.yaml`), and `experiment` witness backfills into `sources.yaml` and `harnesses/*/*.yaml`. |

The completed `Harness specification registry` plan is archived in [ADR 0001: Harness specification registry](../docs/adr/0001-harness-specification-registry.md).

## Portfolio dependency map

`Live harness experiments` builds on the implemented registry layout, citation ledger schema, and six canonical domains recorded in [ADR 0001](../docs/adr/0001-harness-specification-registry.md) to run automated `tmux` probes and backfill verified `experiment` citations:

```mermaid
flowchart LR
  reg["Registry architecture (ADR 0001, implemented)"]
  exp["Live harness experiments (tmux probes & observation ledgers)"]

  reg --> exp
```

## Cross-repository boundaries

`agent-harness-specs` owns factual, declarative harness specifications and their verification experiments:

- **Harness facts, schemas, and observation experiments (`agent-harness-specs`):** canonical taxonomies, per-harness YAML leaves, repo-root `sources.yaml` and `watch.yaml`, offline JSON Schema 2020-12 validators, minimal devshell/checks `flake.nix`, and opt-in `tmux` probe ledgers.
- **Skill packaging and reconciliation (`agent-skills-nix`):** Nix skill builders, catalog reconciliation, and profile activation consuming discovery and scope specs.
- **Plugin packaging and activation (`agent-plugins-nix`):** Nix plugin builders and Home Manager / nix-darwin modules consuming plugin manifest and activation specs.
- **Cross-harness runtime adapters (`agent-plugin-adapters`):** executable adapters compiling or translating hooks and plugins across harnesses.
- **Citation engine and canonical schemas (`citena`):** standalone Clojure (JVM) Phase 1 repository (`github:nhooey/citena`, pinned in `flake.lock`) exporting authoritative offline Draft 2020-12 schemas (`packages.<system>.schemas`: `citations.schema.json`, `sources.schema.json`, `ledger.schema.json`) and deterministic CLI verification (`packages.<system>.citena`: `citena verify`, YAML 1.2 Core Schema via `snakeyaml-engine`, and RFC 8785 JCS canonical hashing) consumed by `agent-harness-specs` and `agent-skills-citena`.
- **Compliance provenance and check placement (`agent-skills-citena`):** skill-specific citation trees, typed compliance checks, and fallback-ladder compilers consuming capability traits, enforcement specs, and `citena` schemas.

## CLI commands

```bash
plans [-C <dir>] check  [plan] [--plans <dir>] [--json] [--stale]          # validate schema, links, lifecycle, order, cycles, and staleness
plans [-C <dir>] ready  [plan] [--plans <dir>] [--json]                    # group unblocked transitions into parallel waves
plans [-C <dir>] status [plan] [--open] [--stale] [--plans <dir>] [--json] # render portfolio totals and domain rollups
plans [-C <dir>] graph  [plan] [--plans <dir>] [--format mermaid|dot]      # export the cross-plan dependency DAG
```
