# Project plans

This directory holds version-controlled declarative plan graphs under `plans/<plan>/`.
Each plan organizes work by domain rather than by task kind, keeping observed reality, timeless desired invariants, and concrete transition steps inside each node.

## Active plans

| Plan | Ownership boundary |
| --- | --- |
| [Harness specification registry](Harness%20specification%20registry/_0-overview.md) | Data-only YAML registry, minimal devshell/checks `flake.nix` (zero runtime adapter code), offline JSON Schema 2020-12 suite, repo-root `sources.yaml` and `watch.yaml` (`git_span`, `web_doc`, `local_cli`, `experiment` witnesses), and Stage 1–2 human/agent reference views across six cohesive domains (canonical tools, lifecycle and hooks, discovery and config, plugin capabilities, permissions and sandboxing, and observability and transcripts) for Claude Code, Antigravity CLI, OpenCode, and OpenAI Codex. |
| [Live harness experiments](Live%20harness%20experiments/_0-overview.md) | Out-of-band `tmux`-driven integration test harness, isolated temp-home/workspace fixtures, domain probe suites, 3-state canary observation ledgers (`experiments/<domain>/<id>/results.yaml`), and `experiment` witness backfills into `sources.yaml` and `harnesses/*/*.yaml`. |

## Portfolio dependency map

`Harness specification registry` delivers the complete data-only specification catalog, devshell/checks `flake.nix`, and citation/ledger schemas with zero runtime adapter code; `Live harness experiments` builds on its citation ledger schema and domain goals to run automated `tmux` probes and backfill verified `experiment` citations:

```mermaid
flowchart LR
  reg["Harness specification registry (data, schemas, checks)"]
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
