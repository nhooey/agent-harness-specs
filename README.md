# agent-harness-specs

`agent-harness-specs` is a declarative, data-only specification registry for coding-agent harnesses.
It maps Claude Code, Antigravity CLI, OpenCode, OpenAI Codex, and xAI Grok Build onto one vendor-neutral vocabulary of tools, lifecycle events, discovery scopes, plugin surfaces, enforcement layers, and observability elements, with every factual claim tied to a cited witness.

## Consumption stages

1. **Human reference:** browse `canonical/` for the shared vocabulary and `harnesses/<harness>/` for per-harness facts, gaps, and verification status.
2. **Agent inference:** coding agents load only the canonical file and harness leaf for the task at hand, routed by [`AGENTS.md`](AGENTS.md).
3. **Programmatic consumption:** compilers and adapters pin `packages.<system>.registry` (a minimal read-only bundle of `canonical/`, `harnesses/`, `experiments/*/*/results.yaml`, and exported Draft 2020-12 `schemas/`), validate against the Babashka/Malli schemas in `schemas/` (or `packages.<system>.schemas`), and read the YAML as data to emit native harness configs and surface capability gaps at build time.

## Layout

| Path | Contents |
| --- | --- |
| [`canonical/`](canonical/) | Harness-agnostic vocabularies: [`traits.yaml`](canonical/traits.yaml) plus one file per domain, enumerated by [`index.yaml`](canonical/index.yaml). |
| [`harnesses/<harness>/`](harnesses/) | `meta.yaml` (identity and version pins) plus one leaf per domain mapping every canonical ID. |
| [`schemas/`](schemas/) | Authoritative Malli schemas (`common.clj`, `canonical.clj`, `harness.clj`, `core.clj`) exported offline as 19 Draft 2020-12 `.schema.json` files via `packages.<system>.schemas`. |
| [`scripts/`](scripts/) | Pure-core/thin-shell Babashka validators (`registry/validate.clj`, `registry/refs.clj`), schema exporter (`export_schemas.clj`), and JSON registry exporter (`export_registry.clj`). |
| [`test/`](test/) | Pure Babashka `clojure.test` unit suite (`registry_test.clj`) for Malli schemas, referential integrity, and citena report evaluation. |
| [`citena/`](citena/) | `citena` project directory holding [`citena.yaml`](citena/citena.yaml) (verification policy), [`sources.yaml`](citena/sources.yaml) (witness catalog keyed by namespaced `source_id`), and [`watch.yaml`](citena/watch.yaml) (upstream watchlist). |
| `experiments/` | Observation ledgers and experiment specs added by [Live harness experiments](plans/Live%20harness%20experiments/_0-overview.md). |
| [`docs/`](docs/) | Architectural decision records ([`docs/adr/`](docs/adr/)), historical discovery research, and synthesis. |
| [`plans/`](plans/) | Declarative plan graphs for registry work. |

## Domains

| Domain | Canonical file | Covers |
| --- | --- | --- |
| Tools | [`canonical/tools.yaml`](canonical/tools.yaml) | 13 tool classes, side-effect profiles, argument slots, native names. |
| Lifecycle and hooks | [`canonical/lifecycle.yaml`](canonical/lifecycle.yaml) | `<domain>.<boundary>` event tree, capability verbs, hook execution models. |
| Discovery and config | [`canonical/discovery.yaml`](canonical/discovery.yaml) | Scopes, path placeholders, artifact classes, precedence, symlink behavior. |
| Plugin capabilities | [`canonical/plugins.yaml`](canonical/plugins.yaml) | Plugin surfaces and packaging invariants. |
| Permissions and sandboxing | [`canonical/permissions-sandbox.yaml`](canonical/permissions-sandbox.yaml) | Permission rule classes, OS sandbox capabilities, bypass surfaces. |
| Observability and transcripts | [`canonical/observability.yaml`](canonical/observability.yaml) | Telemetry channels, signals, transcript elements, fidelity and compaction enums. |

## Capability traits

Optional traits from [`canonical/traits.yaml`](canonical/traits.yaml), as declared in each `harnesses/<harness>/lifecycle.yaml`; open the leaf for evidence and caveats.

| Trait | `claude-code` | `antigravity-cli` | `opencode` | `codex` | `grok-build` |
| --- | --- | --- | --- | --- | --- |
| `trait:stop_veto` | verified | verified | partial | verified | verified |
| `trait:compaction_guard` | partial | unsupported | partial | partial | partial |
| `trait:permission_intercept` | verified | unsupported | verified | verified | unsupported |
| `trait:per_llm_call_transform` | partial | verified | verified | unsupported | unsupported |
| `trait:governance_lifecycle` | verified | unsupported | partial | unsupported | unsupported |
| `trait:runtime_shaping` | partial | unsupported | verified | unsupported | unsupported |
| `trait:native_otel` | verified | unsupported | partial | verified | verified |
| `trait:post_tool_read_modify_write` | verified | verified | verified | partial | verified |
| `trait:push_channels` | verified | unsupported | verified | unverified | unsupported |

## Citations and witnesses

Every `verified` or `partial` record carries claim-level `citations[]` whose `source_id` resolves in [`citena/sources.yaml`](citena/sources.yaml); `unsupported` records may cite negative evidence; `unverified` records carry no citations.
Witnesses use four public kinds from `citena`'s witness union:

- **`vcs_file`:** a file in a public repository pinned to a commit.
- **`web_doc`:** a public documentation page with its retrieval date.
- **`local_cli`:** a read-only command run against an installed harness, with its version.
- **`experiment`:** an observation ledger entry under `experiments/`, backfilled by [Live harness experiments](plans/Live%20harness%20experiments/_0-overview.md).

Private `local_file` witnesses and host-specific paths never enter this repository.

## Sibling repositories

| Repository | Responsibility |
| --- | --- |
| `citena` | Skill-agnostic citation engine (`citena-graal` default), exported offline Draft 2020-12 schemas (`citations`, `config`, `sources`, `watch`, `ledger`, `verify-report`, and more), and `citena verify`. |
| `norma` | Check-policy composer (`norma-graal` default) resolving layered `norma.yaml` policies and `check-fragments.yaml` catalogs against `agent-harness-specs` to emit native configs and `effective-enforcement.yaml`. |
| `agent-skills-citena` | Cited skill composition (`frontier`/`standard`/`compact` projections), `check-fragments.yaml` emission, and fail-closed `effective-enforcement.yaml` consumption. |
| `agent-plugin-adapters` | Executable cross-harness hook and plugin adapters. |
| `agent-plugins-nix` | Nix plugin builders and activation modules. |
| `agent-skills-nix` | Nix skill builders (`passthru.checkFragments`) and catalog reconciliation. |

## Validation

```bash
nix flake check                      # registry pipeline, unit tests, plans check, treefmt
nix build --no-link .#registry       # build minimal read-only registry + schemas bundle
nix build --no-link .#schemas        # export all 19 offline Draft 2020-12 JSON Schemas
nix develop -c validate              # bb -m registry.validate against the working tree
nix develop -c tests                 # bb -m registry-test unit suite
nix develop -c plans-check           # plans check --strict
```

`bb -m registry.validate` ([`scripts/registry/validate.clj`](scripts/registry/validate.clj)) runs, offline and in order:

- Offline export of all 19 Draft 2020-12 JSON Schemas from `schemas.core/export-json-schemas`, checked with `check-jsonschema --check-metaschema` plus a zero-remote-`$id` guard.
- `yamllint --strict` with [`.yamllint.yaml`](.yamllint.yaml) and a structural `yq` guard rejecting anchors, aliases, and merge keys.
- Strict YAML 1.2 parsing via `yq --output-format=json --indent=0` and direct Malli schema validation (`schemas.core/validate`) across canonical, harness, and experiment-spec YAML files (`citena/sources.yaml`, `citena/watch.yaml`, `citena/citena.yaml`, and observation ledgers validate against `citena`'s exported JSON Schemas, with ledger `details` checked against `:ahs/ExperimentDetails`).
- Pure extraction of all claim-level and provenance citations into strict YAML 1.2 (`{schema_version: 1, citations: [...]}`), validated against `citena`'s `citations.schema.json`.
- Pure cross-file referential integrity and per-harness completeness via `registry.refs/check-all` ([`scripts/registry/refs.clj`](scripts/registry/refs.clj)).
- `citena verify --public-only --graph-only --format json --citations <extracted>` (auto-discovering `citena/` with `citena`'s shipped `drift.strict: true` default, plus `--ledger` per ledger), evaluated by `registry.validate/evaluate-citena-report` to fail on non-strict runs or graph, schema, dangling `source_id`, policy, unused-witness, watch-gap, or ledger errors.

## License

Licensed under the [MIT License](LICENSE).
