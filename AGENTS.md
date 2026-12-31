# agent-harness-specs

Declarative, data-only specification registry for coding-agent harnesses (`claude-code`, `antigravity-cli`, `opencode`, `codex`, `grok-build`).
YAML under `canonical/` and `harnesses/` is the source of truth; schemas validate it and scripts check it, with zero runtime adapter code.

## Task routing

Open only the files for your task; each harness leaf maps every canonical ID of its domain.

| Task | Canonical file | Harness leaf |
| --- | --- | --- |
| Author or port a hook | `canonical/lifecycle.yaml`, `canonical/traits.yaml` | `harnesses/<harness>/lifecycle.yaml` |
| Match or rewrite tool calls | `canonical/tools.yaml` | `harnesses/<harness>/tools.yaml` |
| Package or activate a plugin | `canonical/plugins.yaml`, `canonical/discovery.yaml` | `harnesses/<harness>/plugins.yaml`, `harnesses/<harness>/discovery.yaml` |
| Place skills, rules, settings, or MCP servers | `canonical/discovery.yaml` | `harnesses/<harness>/discovery.yaml` |
| Compile a compliance check onto the fallback ladder | `canonical/traits.yaml`, `canonical/permissions-sandbox.yaml` | `harnesses/<harness>/permissions-sandbox.yaml`, `harnesses/<harness>/lifecycle.yaml` |
| Inspect telemetry, transcripts, or compaction | `canonical/observability.yaml` | `harnesses/<harness>/observability.yaml` |
| Check versions and upstream links | `canonical/index.yaml` | `harnesses/<harness>/meta.yaml` |
| Resolve a citation | `citena/sources.yaml` | — |

Authoritative Malli schemas live in `schemas/` (`common.clj`, `canonical.clj`, `harness.clj`, `core.clj`) and export 19 offline Draft 2020-12 `.schema.json` files via `packages.<system>.schemas` (listed in `canonical/index.yaml` plus `registry.schema.json`).

## Authoring invariants

- **Strict YAML 1.2 Core Schema:** no anchors, aliases, merge keys, or duplicate keys; booleans are `true`/`false` only; `yamllint` and a structural `yq` guard enforce this.
- **Malli schemas + offline JSON Schema 2020-12 export:** schemas in `schemas/*.clj` close every record with `{:closed true}`, enforce `verification_status` ↔ `citations` invariants, and export self-contained Draft 2020-12 `.schema.json` files (`#/$defs/`, zero remote `$id`) via `scripts/export_schemas.clj` and `packages.<system>.schemas`.
- **Canonical IDs stay vendor-neutral:** proprietary names (`PreToolUse`, `tool.execute.before`, `run_command`) appear only as values in harness leaves.
- **Complete coverage:** every canonical ID appears in every harness leaf of its domain, as a mapping or an explicit `unsupported`/`unverified` entry.
- **Verification status drives citations:** `verified` and `partial` require `citations` (`minItems: 1`); `unsupported` permits them for negative evidence; `unverified` forbids them.
- **Unsupported means absent:** `unsupported` entries keep `native_name: null`, `mappings: []`, or `locations: []`.
- **Witnesses live in `citena/sources.yaml`:** namespaced `source_id`s (`claude-code/*`, `antigravity-cli/*`, `opencode/*`, `codex/*`, `grok-build/*`, `shared/*`) using only `vcs_file`, `web_doc`, `local_cli`, or `experiment` witnesses; `experiment` witnesses come only from `experiments/` ledgers.
- **Structural anchoring only:** citations name sources and sections (`notes`, `container`), never raw line numbers or `line_range`.
- **Provenance pins:** `harnesses/<harness>/meta.yaml` records `verified_local_version`, `verified_docs_version`, and `verified_at`; a leaf may override them with a `verification` block.
- **No host details:** paths use placeholders from `canonical/discovery.yaml` (`$HOME`, `$XDG_CONFIG_HOME`, `$PROJECT_ROOT`, ...); never `/Users/`, `/home/`, or private repository names.
- **Data only:** no runtime adapters, code generators, or build wrappers beyond `flake.nix` checks, `schemas/*.clj`, `scripts/`, and `test/`.

## Validation

- `nix flake check` runs the Babashka registry validator (`checks.<system>.registry`), unit tests (`checks.<system>.tests`), `registry-json-drift`, `plans check --strict`, and `treefmt` (`nixfmt`, `rumdl`, `markdown-sentence-per-line`).
- `nix build --no-link .#registry` builds a minimal read-only registry bundle (`canonical/`, `harnesses/`, `experiments/*/*/results.yaml`, and exported Draft 2020-12 `schemas/`) for pinned downstream consumers.
- `nix build --no-link .#schemas` exports all 19 Draft 2020-12 `.schema.json` files offline from `schemas.core`.
- `nix develop -c validate` runs `bb -m registry.validate` and `nix develop -c tests` runs `bb -m registry-test` against the working tree; new files must be `git add`ed before `nix flake check` sees them.

## Conventions

- Write one sentence per line in Markdown and wrap paths, flags, commands, and identifiers in backticks.
- Track work as declarative plans under `plans/`; leaves move to `state: implemented` with the commit that lands them.
- Project skills are declared in `.agents/skills.yaml` and reconciled via `direnv` (`.envrc`).
