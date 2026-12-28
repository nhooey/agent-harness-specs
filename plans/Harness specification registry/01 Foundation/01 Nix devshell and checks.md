---
state: implemented
observed-commit: fd64a19
touches:
  - flake.nix
  - flake.lock
  - .envrc
  - .gitignore
  - .rumdl.toml
  - .yamllint.yaml
  - bb.edn
  - scripts/registry/validate.clj
  - scripts/registry/refs.clj
  - scripts/export_schemas.clj
  - scripts/check_sentence_per_line.clj
  - test/registry_test.clj
---

# Nix devshell and checks

## Observed state

The repository on `master` (`fd64a19`) contains `.envrc` (`use skills`), `.gitignore`, and `.agents/skills.yaml`, with no `flake.nix`, `flake.lock`, `.rumdl.toml`, `.yamllint.yaml`, or validation scripts.
Required verification tools (`check-jsonschema`, `yq-go`, `rumdl`, `yamllint`, and `citena`) are neither pinned offline nor guaranteed to exist on the host `PATH`.

## Desired state

- `flake.nix` and `flake.lock` use `flake-parts`, `nix-systems/default`, `numtide/devshell`, and `numtide/treefmt-nix` to provision an offline devshell, exported JSON Schemas (`packages.${system}.schemas`), and `checks.${system}` with zero runtime adapter code:
  - **Pinned inputs:** `citena` (`git+ssh://git@github.com/nhooey/citena`, locked in `flake.lock`, never embedding a commit rev in the input URL) supplying `packages.<system>.schemas`, `packages.<system>.citena`, and offline Malli jars from `citena.passthru.deps-cache`, `declarative-plans` (`plans`), `document-skills` (`markdown-sentence-per-line`), and `nixpkgs` supplying `babashka`, `check-jsonschema`, `yq-go`, `rumdl`, `yamllint`, `tmux`, and `sqlite3`.
  - **Tracked standalone configs and Babashka validators (zero inline multi-line scripts in `flake.nix`):**
    - `.rumdl.toml`: Markdown structural lint rules for repository `.md` files.
    - `.yamllint.yaml`: strict YAML 1.2 lint configuration forbidding YAML anchors (`&`), aliases (`*`), merge keys (`<<:`), and duplicate mapping keys (`key-duplicates`).
    - `bb.edn`: Babashka classpath config pointing at `.`, `scripts`, and `test`.
    - `scripts/registry/validate.clj`: exports all 18 Draft 2020-12 JSON Schemas offline and checks metaschemas + zero remote `$id`, runs `yamllint --strict` and the `yq` anchor/alias/merge-key guard, parses YAML 1.2 strictly via `yq --output-format=json --indent=0`, validates canonical, harness, and experiment-spec files directly against Malli (`schemas.core/validate`), validates `sources.yaml` and observation ledgers against `<citena-schemas>/sources.schema.json` and `ledger.schema.json` (plus `:ahs/ExperimentDetails` on `.details`), extracts claim-level `citations[]` against `<citena-schemas>/citations.schema.json`, runs pure `registry.refs/check-all`, and evaluates `citena verify --strict --format json` via pure `evaluate-citena-report`.
    - `scripts/registry/refs.clj`: pure zero-I/O cross-file referential integrity checker across `canonical/`, `harnesses/`, `sources.yaml`, and `watch.yaml` (including `portable_baseline`, `lifecycle.yaml` traits keyset, privacy `/Users/`/`/home/` guard, public witness kinds, unused witnesses, `$VAR` path placeholders, `unsupported` invariants, `root_env_overrides` ownership, unique `fallback_layers` orders, complete canonical coverage, and `canonical/index.yaml` consistency).
    - `scripts/export_schemas.clj`: thin CLI shell exporting all 18 offline Draft 2020-12 JSON Schemas from `schemas.core/export-json-schemas` into `--out <dir>` (`packages.${system}.schemas`).
    - `scripts/check_sentence_per_line.clj`: pure-core/thin-shell `treefmt` wrapper around `markdown-sentence-per-line` filtering standalone GFM alert markers (`> [!NOTE]`, etc.).
    - `test/registry_test.clj`: pure `clojure.test` unit suite covering Malli schema constraints, exported schema invariants, `registry.refs/check-all`, `filter-alert-findings`, and `evaluate-citena-report`.
  - **`checks.${system}`:** runs `registry` (`bb -m registry.validate`), `tests` (`bb -m registry-test`), `plans` (`plans check --strict`), and `treefmt` (`nixfmt`, `rumdl-check`, and `markdown-sentence-per-line`).
- `.envrc` loads `use flake` alongside `use skills` and `source_env_if_exists .envrc.local`.
- `.gitignore` excludes Nix build symlinks (`/result`, `/result-*`).

## Transition

- Create standalone tracked configs `.rumdl.toml`, `.yamllint.yaml`, and `bb.edn`.
- Create pure-core/thin-shell Babashka scripts `scripts/registry/validate.clj`, `scripts/registry/refs.clj`, `scripts/export_schemas.clj`, `scripts/check_sentence_per_line.clj`, and unit tests `test/registry_test.clj`.
- Author `flake.nix` using `flake-parts`, `nix-systems/default`, `numtide/devshell`, and `numtide/treefmt-nix` collecting the 6 pure-Clojure Malli jars from `citena.passthru.deps-cache`, exporting `packages.${system}.schemas`, wiring `checks.${system}` (`registry`, `tests`, `plans`, `treefmt`), and exposing `devshells.default` without pulling `packages.${system}.schemas`.
- Update `.envrc` (`use flake` + `use skills`) and `.gitignore` (`/result`, `/result-*`).
- Verify `nix develop` exposes `bb`, `check-jsonschema`, `yq` (`mikefarah/yq` `v4+`), `rumdl`, `yamllint`, `citena`, `plans`, `markdown-sentence-per-line`, `tmux`, and `sqlite3`, verify `nix build --no-link .#schemas` emits 18 Draft 2020-12 `.schema.json` files, and verify `nix flake check` exits `0`.
