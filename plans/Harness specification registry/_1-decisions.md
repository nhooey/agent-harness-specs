# Harness specification registry — architectural decisions

Trade-offs and rejected alternatives shaping the declarative registry layout, data format, devshell/checks flake, initial harness set, and citation model.

## 1. Per-harness directory per domain vs. monolithic harness files

**Decision:** store each harness as a directory `harnesses/<harness>/` containing `meta.yaml` plus one YAML file per cohesive domain (`tools.yaml`, `lifecycle.yaml`, `discovery.yaml`, `plugins.yaml`, `permissions-sandbox.yaml`, `observability.yaml`), paired with a single repo-root `sources.yaml` witness catalog (using namespaced `source_id`s: `claude-code/*`, `antigravity-cli/*`, `opencode/*`, `codex/*`, `shared/*`) and a separate repo-root `watch.yaml` watchlist.

| Option | Strengths | Concrete constraint that accepts or rejects it |
| --- | --- | --- |
| **Per-harness directory with 6 cohesive domain files + repo-root `sources.yaml`/`watch.yaml`** *(selected)* | Orthogonal edits across domains, minimal token load for Stage 2 agents reading one domain, clean separation between security enforcement (`permissions-sandbox.yaml`) and live/persisted observability (`observability.yaml`), zero `source_id` collisions across harnesses, direct fit for `citena verify --sources sources.yaml --watch watch.yaml` | Small file-count overhead (7 YAML files per harness), easily navigated via `AGENTS.md` and `README.md` |
| **Single monolithic `harnesses/<harness>.yaml`** | Fewer files on disk | Rejected: every domain edit touches the same file (serializing parallel work), mixes unrelated concerns, and forces agents to read all six domains when querying one |
| **Conflate live telemetry inside the permissions domain** | Keeps transcripts separate from live OTel | Rejected: splits observability across two files while coupling security-boundary edits and compliance fallback queries to TUI/telemetry churn |
| **Per-harness `harnesses/<harness>/sources.yaml`** | Co-locates witness entries inside each harness folder | Rejected: causes `source_id` collisions across shared upstreams (`speakeasy-api/agenthooks`, `agent-plugins-nix`, `agent-skills-nix`) and diverges from `citena`'s single-catalog `sources.schema.json` layout |

## 2. Data format: YAML 1.2 Core Schema + Malli schemas with offline JSON Schema 2020-12 export

**Decision:** author specs in YAML restricted to strict YAML 1.2 Core Schema matching `citena`'s `snakeyaml-engine` loader (explicit booleans `true`/`false`, unquoted ISO-8601 dates and `on`/`off`/`yes`/`no` preserved as strings, zero YAML anchors, aliases, merge keys, or duplicate mapping keys), enforced by `yamllint` and a structural `yq` guard, validated directly in Babashka against authoritative Malli schemas in `schemas/*.clj`, and exported offline as 18 Draft 2020-12 `.schema.json` files (`packages.<system>.schemas`) alongside `citena`'s `packages.<system>.schemas`.

| Option | Strengths | Concrete constraint that accepts or rejects it |
| --- | --- | --- |
| **YAML 1.2 + Malli schemas + exported JSON Schema 2020-12 + `yamllint`** *(selected)* | Readable multi-line notes and comments, native `null` for unsupported harness capabilities, single source of truth in `schemas/*.clj` mirroring `citena`'s Malli + Draft 2020-12 exporter, universal polyglot consumption via `packages.<system>.schemas` | Requires `yamllint` and `yq` anchor/alias/merge-key checks plus strict YAML 1.2 parsing via `yq --output-format=json` (never SnakeYAML 1.1) |
| **TOML** | Unambiguous scalar typing and comments | Rejected: no native `null` value (awkward for explicitly modeling unsupported harness capabilities and null native names) and verbose deep nesting beyond two levels |
| **JSON / JSONC** | Native JSON Schema target with zero YAML typing pitfalls | Rejected: plain JSON disallows inline rationale comments, and JSONC lacks universal parser support across offline schema validators and downstream languages |
| **CUE / Nickel / Dhall** | Unified schema and data evaluation | Rejected: adds bespoke toolchain requirements for Stage 1–2 human and LLM readers and downstream polyglot compilers |

## 3. Minimal devshell/checks `flake.nix` vs. flake-less or embedded codegen

**Decision:** add a minimal `flake-parts` + `nix-systems/default` + `numtide/devshell` + `numtide/treefmt-nix` `flake.nix` + `flake.lock` in `01 Foundation` with zero runtime adapter code, pinning `citena` (`packages.<system>.schemas`, `packages.<system>.citena`, and offline Malli jars from `citena.passthru.deps-cache`), `declarative-plans` (`plans`), `document-skills` (`markdown-sentence-per-line`), `babashka`, `check-jsonschema`, `yq-go`, `rumdl`, `yamllint`, `tmux`, and `sqlite3`, with tracked standalone validation configs and pure-core/thin-shell Babashka validators (`.rumdl.toml`, `.yamllint.yaml`, `bb.edn`, `scripts/registry/validate.clj`, `scripts/registry/refs.clj`, `scripts/export_schemas.clj`, `scripts/check_sentence_per_line.clj`, `test/registry_test.clj`) wired into `checks.${system}` and `packages.${system}.schemas`.

| Option | Strengths | Concrete constraint that accepts or rejects it |
| --- | --- | --- |
| **Minimal devshell + checks `flake.nix` with Babashka + Malli validators (zero runtime adapter code)** *(selected)* | Guarantees offline reproducibility for `citena` schemas, Malli jars, and CLI, provisions `check-jsonschema`/`yq-go`/`rumdl`/`yamllint` absent from host `PATH`, enforces all invariants and unit tests in `nix flake check`, and preserves zero runtime adapter code | Adds `flake.nix`/`flake.lock`, `bb.edn`, and pure-core/thin-shell Babashka validator scripts under `scripts/` and `test/` |
| **Strictly flake-less repository relying on ambient host `PATH`** | Zero Nix files | Rejected: `check-jsonschema`, `yq-go`, `rumdl`, and `yamllint` are not guaranteed on host `PATH`, and `nix build github:nhooey/citena#schemas` tracks a floating remote ref requiring network access |
| **Embed a Rust/Babashka adapter or code generator up front** | Auto-generates Markdown tables and adapters in-repo | Rejected: violates the separation between declarative specs (`agent-harness-specs`) and runtime adapters (`agent-plugin-adapters`) |
| **Adopt OpenTelemetry Weaver directly** | Mature YAML-to-Markdown and codegen pipeline | Rejected as a hard dependency: Weaver's metamodel is hardwired to observe-only telemetry signals and cannot natively express synchronous interception verbs, plugin manifests, or transcript schemas |

## 4. Initial four-harness set upfront

**Decision:** populate all six domains upfront for all four active estate harnesses (`claude-code`, `antigravity-cli`, `opencode`, and `codex`) across Domains `01`–`07`.

| Option | Strengths | Concrete constraint that accepts or rejects it |
| --- | --- | --- |
| **All 4 estate harnesses upfront (`claude-code`, `antigravity-cli`, `opencode`, `codex`)** *(selected)* | Exercises Codex's distinct shapes (TOML `config.toml`, `$CODEX_HOME`, combined `apply_patch` tool, feature-flag stability gates, hook trust flags, rollout-to-SQLite migration) during v1 schema design instead of reopening six domain schemas after validation, and unblocks all `Live harness experiments` probe leaves cleanly | Requires inspecting `codex` CLI/docs alongside the three originally researched harnesses while authoring each domain; defers Cursor, Gemini CLI, and Copilot CLI to post-v1 additive PRs |
| **3 harnesses first, then `codex` in `08`** | Uses existing prose research for initial pass | Rejected: mutates `canonical/index.yaml` after full-registry validation, risks breaking six frozen schemas late, and creates cross-plan dependency bottlenecks for `Live harness experiments` |
| **All 10 `speakeasy-api/agenthooks` harnesses upfront** | Maximum initial breadth | Rejected: high verification cost and staleness risk before the 6-domain schema shape stabilizes on the estate's active harnesses |

## 5. Claim-level citations, `unsupported` cardinality, and `experiment` backfill separation

**Decision:** attach structured claim-level `citations[]` matching `citena`'s merged schemas (`citations.schema.json`, `sources.schema.json`, `ledger.schema.json`)—requiring `minItems: 1` on `verified` and `partial`, allowing optional citations (recommended when explicit negative evidence exists) on `unsupported`, and forbidding citations on `unverified`—while keeping `Harness specification registry` strictly on `git_span`, `web_doc`, and `local_cli` witnesses (zero dangling `experiments/` references) and letting [Live harness experiments](../Live%20harness%20experiments/_0-overview.md) backfill verified `citena.ExperimentWitness` entries in `sources.yaml` plus `source_id` citations in `harnesses/*/*.yaml`.

| Option | Strengths | Concrete constraint that accepts or rejects it |
| --- | --- | --- |
| **Registry cites `git_span`/`web_doc`/`local_cli`; `Live harness experiments` backfills `experiment` witnesses; `unsupported` citations optional** *(selected)* | Breaks the chicken-and-egg cycle between registry leaves and experiment specs, aligns verbatim with `citena`'s `unsupported` policy (avoiding rubber-stamp links for undocumented absences), and keeps `citena verify` passing cleanly at every stage | Undocumented runtime quirks start as `local_cli` or `unverified` until `Live harness experiments` executes probes and upgrades them |
| **Require `minItems: 1` citations on `unsupported` and pre-cite `experiments/` in registry leaves** | Uniform cardinality across three statuses | Rejected: upstream docs rarely enumerate every missing feature explicitly (encouraging rubber-stamp links), and citing `experiments/` before `Live harness experiments` creates `spec.yaml` fails offline validation |
| **Embed the `tmux` integration test runner inside this plan** | Automated observations land immediately alongside YAML specs | Rejected: blocks the specification catalog on building cross-harness interactive test infrastructure |
