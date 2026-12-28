---
state: implemented
needs:
  - foundation-goal
  - canonical-tools-goal
  - lifecycle-and-hooks-goal
  - discovery-and-config-goal
  - plugin-capabilities-goal
  - permissions-and-sandboxing-goal
  - observability-and-transcripts-goal
  - views-and-validation-goal
---

# Harness specification registry

Declarative, data-only YAML specification registry, authoritative Babashka/Malli schemas with offline Draft 2020-12 JSON Schema export (`packages.<system>.schemas`), repo-root `sources.yaml`/`watch.yaml` witness catalog, and devshell/checks `flake.nix` across six cohesive coding-agent domains for Claude Code, Antigravity CLI, OpenCode, and OpenAI Codex.

## Observed state

The repository holds the root skeleton (`README.md`, `AGENTS.md`, `CLAUDE.md` symlink, MIT `LICENSE`, `.agents/skills.yaml`, `.envrc`, `.gitignore`) on `master` (`fd64a19`), alongside historical synthesis in [`docs/synthesis.md`](../../docs/synthesis.md) and research reports in [`docs/research/`](../../docs/research/).
No `flake.nix`, canonical YAML specifications, per-harness mapping files, JSON Schema 2020-12 definitions, repo-root `sources.yaml`/`watch.yaml`, or populated reference index exist in the repository.

## Non-goals

- Runtime adapter code, CLI compilers, hook wrappers, and Nix plugin/skill builders are out of scope (`agent-plugin-adapters`, `agent-plugins-nix`, and `agent-skills-nix` own executable code and packaging).
- Compliance policy rules, structural taste lints, and provenance trees belong to `agent-skills-citena` and domain skill repositories.
- Volatile model catalogs, pricing tables, token limits, and exhaustive CLI flag dumps are excluded unless a flag or environment variable directly governs a specified harness surface (such as telemetry opt-in or log paths).
- Executable `tmux`-driven integration tests, live experiment runners, and `experiment` witness backfills belong to [Live harness experiments](../Live%20harness%20experiments/_0-overview.md); this plan defines only the declarative citation/experiment schemas and cites verified `git_span`, `web_doc`, and `local_cli` witnesses.
- `flake.nix` in `01 Foundation` provides only a minimal offline devshell, exported JSON Schemas (`packages.<system>.schemas`), and validation checks (`checks.${system}`), never runtime adapter packages or code generators.

## Rabbit holes

> [!WARNING]
> Do not turn per-harness YAML leaves into prose essays or speculative assumptions copied from model memory; every `verified` or `partial` claim must cite a verified upstream document or local CLI inspection (`git_span`, `web_doc`, `local_cli`), and unverified claims must carry `verification_status: unverified` with zero citations.

- Do not mirror one harness's proprietary vocabulary (such as Claude Code's `PreToolUse` or OpenCode's `tool.execute.before`) into canonical IDs; proprietary names belong strictly in per-harness leaves.
- Do not put remote `$id` URLs in JSON Schema 2020-12 files, because offline validators such as `check-jsonschema` fail or attempt network fetches in sandboxed builds.
- Do not fold all domains for a harness into one monolithic YAML file, because mixed-domain files create cross-domain edit conflicts and force agents to load irrelevant sections.
- Do not cite non-existent `experiments/` specs from `Harness specification registry` leaves; `experiment` witnesses (`citena.ExperimentWitness` in `sources.yaml`) are backfilled exclusively by [Live harness experiments](../Live%20harness%20experiments/_0-overview.md).

## Architecture and domain split

The registry separates harness-agnostic canonical models (`canonical/*.yaml`) from per-harness factual leaves (`harnesses/<harness>/*.yaml`), backed by authoritative Malli schemas (`schemas/*.clj`) exporting offline Draft 2020-12 JSON Schemas (`packages.<system>.schemas`), a single repo-root witness catalog (`sources.yaml`) and watchlist (`watch.yaml`), and a devshell/checks `flake.nix`.
Every harness directory (`claude-code`, `antigravity-cli`, `opencode`, `codex`) carries a `meta.yaml` pinning `verified_local_version`, `verified_docs_version`, `verified_at`, and primary navigation links, plus one YAML file per specification domain so domains stay orthogonal and cheap for agents to read selectively.

- **[01 Foundation](01%20Foundation/_0-overview.md):** minimal devshell + checks `flake.nix`/`flake.lock` pinning `citena` (`packages.<system>.schemas`, `packages.<system>.citena`, and offline Malli jars from `citena.passthru.deps-cache`), standalone validation configs and pure-core/thin-shell Babashka validators (`.rumdl.toml`, `.yamllint.yaml`, `bb.edn`, `scripts/registry/validate.clj`, `scripts/registry/refs.clj`, `scripts/export_schemas.clj`, `scripts/check_sentence_per_line.clj`, `test/registry_test.clj`), authoritative Malli schemas (`schemas/common.clj`, `schemas/canonical.clj`, `schemas/harness.clj`, `schemas/core.clj`) exported via `packages.<system>.schemas`, four-harness `meta.yaml`, capability traits and fallback-ladder vocabulary, and repo-root `sources.yaml` + `watch.yaml`.
- **[02 Canonical tools](02%20Canonical%20tools/_0-overview.md):** canonical 13-class built-in tool taxonomy (`shell`, `file_read`, `file_write`, `file_edit`, `file_search`, `content_search`, `web_fetch`, `web_search`, `mcp`, `skill`, `subagent`, `user_prompt`, `todo`) and per-harness native tool names and key argument slots across all four harnesses.
- **[03 Lifecycle and hooks](03%20Lifecycle%20and%20hooks/_0-overview.md):** hierarchical `<domain>.<boundary>` lifecycle event tree, execution models, wire protocols, per-event input paths and decision encodings, hook env vars, multi-hook semantics, matchers, fail-open/closed policies, and fidelity gaps.
- **[04 Discovery and config](04%20Discovery%20and%20config/_0-overview.md):** canonical configuration scopes (`org`, `personal`, `project`, `project_local`, `plugin`, `builtin`), root override env vars, traversal modes, artifact classes, declared manifest tiers, file formats, drop-in directories, rule triggers, scope precedence, and symlink resolution behavior.
- **[05 Plugin capabilities](05%20Plugin%20capabilities/_0-overview.md):** canonical plugin capability surface (manifests, hooks, skills, commands, custom tools, MCP servers, subagents, rules, push channels, runtime transforms, TUI surfaces) and per-harness packaging and activation invariants.
- **[06 Permissions and sandboxing](06%20Permissions%20and%20sandboxing/_0-overview.md):** native permission gates, approval-cache bypass controls, OS sandbox integration, structured bypass surfaces, and fallback-ladder target classes.
- **[07 Observability and transcripts](07%20Observability%20and%20transcripts/_0-overview.md):** live observability surfaces (OTel metrics/logs/traces, CLI `--log-file`, `event-logger.ts`, `statusLine`, `OSC 9;4`), on-disk transcript/database formats, persisted versus omitted elements, symlink/hash fidelity, compaction markers, post-compaction survival, and live snapshot hook requirements.
- **[08 Views and validation](08%20Views%20and%20validation/_0-overview.md):** authoritative `canonical/index.yaml` manifest, composed offline validation across all four harnesses, and expanded Stage 1–2 human and agent reference docs (`README.md`, `AGENTS.md`, `CLAUDE.md`).

```mermaid
flowchart LR
  d01["01 Foundation"]
  d02["02 Canonical tools"]
  d03["03 Lifecycle and hooks"]
  d04["04 Discovery and config"]
  d05["05 Plugin capabilities"]
  d06["06 Permissions and sandboxing"]
  d07["07 Observability and transcripts"]
  d08["08 Views and validation"]

  d01 --> d02
  d01 --> d03
  d01 --> d04
  d01 --> d05
  d01 --> d06
  d01 --> d07
  d01 --> d08
  d02 --> d03
  d02 --> d08
  d03 --> d05
  d03 --> d06
  d03 --> d07
  d03 --> d08
  d04 --> d05
  d04 --> d07
  d04 --> d08
  d05 --> d08
  d06 --> d08
  d07 --> d08
```

See [`_1-decisions.md`](_1-decisions.md) for registry layout, format, devshell/checks flake, harness-scope, and citation trade-offs.

## Desired state

- `flake.nix` and `flake.lock` provision an offline devshell and `checks.${system}` pinning `citena` (`packages.<system>.schemas`, `packages.<system>.citena`) and validation tools with zero runtime adapter code.
- `canonical/` defines harness-agnostic YAML registries for shared traits and all six cohesive domains (`tools`, `lifecycle`, `discovery`, `plugins`, `permissions-sandbox`, `observability`) using stable, vendor-neutral identifiers.
- `harnesses/<harness>/` provides verified, version-pinned domain leaves for `claude-code`, `antigravity-cli`, `opencode`, and `codex`, mapping every canonical identifier to native names, capabilities, explicit `null`/unsupported gaps, and verification provenance referencing repo-root `sources.yaml`.
- `schemas/` provides authoritative Malli schemas (`common.clj`, `canonical.clj`, `harness.clj`, `core.clj`) covering every canonical, per-harness, and experiment YAML file with `{:closed true}` maps, explicit `verification_status` ↔ `citations` invariants, and offline Draft 2020-12 JSON Schema export via `packages.<system>.schemas`.
- Top-level `README.md`, `AGENTS.md`, and `CLAUDE.md` give humans (Stage 1) and coding agents (Stage 2) direct, low-token navigation into the YAML source of truth without duplicating mutable prose matrices by hand.
- The repository contains declarative data, schemas, validation checks, and documentation only, with zero runtime adapter code.

### Check

- `nix flake check` exits `0`, running the Babashka registry validator (`scripts/registry/validate.clj` with direct Malli validation, offline Draft 2020-12 schema export + metaschema check, strict YAML 1.2 `yamllint` + `yq` anchor/alias/merge-key guard, pure `registry.refs/check-all`, and `citena verify --strict`), pure Babashka unit tests (`test/registry_test.clj`), `plans check`, and `treefmt`.
- Every cross-file reference (canonical event IDs, canonical tool IDs, trait IDs, scope IDs, and `source_id`s cited in `harnesses/*/*.yaml`) resolves to a defined canonical entry or repo-root `sources.yaml` witness with zero dangling identifiers.
- Every harness directory includes `meta.yaml` with `verified_local_version`, `verified_docs_version`, and `verified_at`; every `verified` or `partial` claim carries at least one structured citation (`git_span`, `web_doc`, or `local_cli`; never private `local_file` paths and zero dangling `experiments/` citations); `unsupported` permits optional citations (recommended when negative evidence exists); and `unverified` forbids citations.
- All Markdown documents pass `rumdl` and sentence-per-line formatting rules, and `plans check` passes with zero errors or warnings.
