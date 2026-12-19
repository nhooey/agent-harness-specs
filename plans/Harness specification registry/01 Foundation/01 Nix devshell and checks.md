---
state: approved
observed-commit: fd64a19
touches:
  - flake.nix
  - flake.lock
  - .envrc
  - .gitignore
  - .rumdl.toml
  - .yamllint.yaml
  - scripts/validate-registry.sh
  - scripts/check-refs.jq
---

# Nix devshell and checks

## Observed state

The repository on `master` (`fd64a19`) contains `.envrc` (`use skills`), `.gitignore`, and `.agents/skills.yaml`, with no `flake.nix`, `flake.lock`, `.rumdl.toml`, `.yamllint.yaml`, or validation scripts.
Required verification tools (`check-jsonschema`, `yq-go`, `rumdl`, `yamllint`, and `citena`) are neither pinned offline nor guaranteed to exist on the host `PATH`.

## Desired state

- `flake.nix` and `flake.lock` use `flake-parts`, `nix-systems/default`, `numtide/devshell`, and `numtide/treefmt-nix` to provision an offline devshell and `checks.${system}` with zero runtime adapter code:
  - **Pinned inputs:** `citena` (`github:nhooey/citena`, locked in `flake.lock`, never embedding a commit rev in the input URL) supplying `packages.<system>.schemas` and `packages.<system>.citena`, `declarative-plans` (`plans`), `document-skills` (`markdown-sentence-per-line`), and `nixpkgs` supplying `check-jsonschema`, `yq-go`, `jq`, `rumdl`, `yamllint`, `bb`, `tmux`, and `sqlite3`.
  - **Tracked standalone configs and scripts (zero inline multi-line scripts in `flake.nix`):**
    - `.rumdl.toml`: Markdown structural lint rules for repository `.md` files.
    - `.yamllint.yaml`: strict YAML 1.2 lint configuration forbidding YAML anchors (`&`), aliases (`*`), merge keys (`<<:`), and duplicate mapping keys (`key-duplicates`).
    - `scripts/validate-registry.sh`: runs offline JSON Schema validation (`check-jsonschema`) across `canonical/` and `harnesses/`, validates `sources.yaml` against `<citena-schemas>/sources.schema.json`, extracts claim-level `citations[]` from `harnesses/*/*.yaml` into a `{schema_version: 1, citations: [...]}` document validated against `<citena-schemas>/citations.schema.json`, validates any `experiments/*/*/spec.yaml` and `results.yaml` (`<citena-schemas>/ledger.schema.json` pass 1 + `schemas/experiment-details.schema.json` pass 2 on `.details`), and invokes `citena verify --sources sources.yaml --citations <extracted> --watch watch.yaml` (plus `--ledger` for present observation ledgers).
    - `scripts/check-refs.jq`: checks cross-file referential integrity across `canonical/`, `harnesses/`, and `sources.yaml` (zero dangling canonical tool, event, trait, scope, or `source_id` references and zero missing domain leaves per registered harness).
  - **`checks.${system}`:** runs offline JSON Schema validation (`scripts/validate-registry.sh`), `yamllint`, `citena verify`, `scripts/check-refs.jq`, `plans check`, and `treefmt` (formatting plus `rumdl` and `markdown-sentence-per-line`), handling not-yet-populated registry directories gracefully until downstream domains land.
- `.envrc` loads `use flake` alongside `use skills` and `source_env_if_exists .envrc.local`.
- `.gitignore` excludes Nix build symlinks (`/result`, `/result-*`).

## Transition

- Create standalone tracked configs `.rumdl.toml` and `.yamllint.yaml` (enforcing strict YAML 1.2 with zero anchors, aliases, merge keys, or duplicate keys).
- Create standalone `scripts/validate-registry.sh` and `scripts/check-refs.jq` with strict error handling and empty-phase guards.
- Author minimal `flake.nix` using `flake-parts`, `nix-systems/default`, `numtide/devshell`, and `numtide/treefmt-nix` referencing the tracked scripts and pinning `citena` without a rev in the URL, then generate `flake.lock`.
- Update `.envrc` (`use flake` + `use skills`) and `.gitignore` (`/result`, `/result-*`).
- Verify `nix develop` exposes `check-jsonschema`, `yq` (`mikefarah/yq` `v4+`), `jq`, `rumdl`, `yamllint`, `citena`, `plans`, `markdown-sentence-per-line`, `bb`, `tmux`, and `sqlite3`, confirm `.yamllint.yaml` rejects negative fixtures containing `&anchor`, `*alias`, `<<:`, and duplicate keys, and verify `nix flake check` exits `0`.
