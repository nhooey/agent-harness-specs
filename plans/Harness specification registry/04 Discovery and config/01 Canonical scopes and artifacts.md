---
state: approved
observed-commit: fd64a19
needs:
  - registry-layout-and-envelope
touches:
  - canonical/discovery.yaml
  - schemas/canonical/discovery.schema.json
  - schemas/harness/discovery.schema.json
---

# Canonical scopes and artifacts

## Observed state

No canonical taxonomy of configuration scopes, discoverable agent artifacts, path placeholders, traversal modes, or scope collision semantics exists in the repository.

## Desired state

- `canonical/discovery.yaml` defines:
  - **Canonical scopes:** `scope.org` (enterprise/managed system policy), `scope.personal` (user-level global), `scope.project` (repository/workspace-local), `scope.project_local` (untracked local override such as `settings.local.json`), `scope.plugin` (bundled inside an installed plugin), and `scope.builtin` (shipped inside the harness binary/package).
  - **Canonical path placeholders & root overrides:** `$HOME`, `$XDG_CONFIG_HOME`, `$XDG_DATA_HOME`, `$XDG_STATE_HOME`, `$PROJECT_ROOT`, `$MACOS_APP_SUPPORT`, `$LINUX_ETC`, plus `root_env_overrides` (`CLAUDE_CONFIG_DIR`, `CODEX_HOME`, `OPENCODE_CONFIG_DIR`).
  - **Artifact classes:** `artifact.skills`, `artifact.rules`, `artifact.settings`, `artifact.hooks`, `artifact.mcp_servers`, `artifact.commands`, `artifact.subagents`, `artifact.plugins_registry`.
  - **Discovery mechanics & formats:** `traversal_mode` (`repo_root | cwd_to_root | fixed`), `declared_manifest_tier` (indirection registries such as `skills.json`, `rules.json`, `plugins.json`), `file_format` (`json`, `jsonc`, `toml`, `markdown`), `drop_in_dir` (such as `managed-settings.d/*.json`), `rule_triggers` (`always_on`, `model_decision`, `glob_scoped`), and an explicit distinction between raw harness discovery (`agy`) and external wrapper layers (`agy-env`).
  - **Collision and merge semantics:** `shadow` (higher-precedence scope hides lower), `merge_deep` (maps merged recursively), `append_ordered` (concatenated in scope order), `error` (collision rejected).
  - **Symlink & Nix-store attributes:** `follows_directory_symlinks`, `follows_file_symlinks`, `tolerates_readonly_store_paths`, `resolves_realpath_in_logs`.
- `schemas/canonical/discovery.schema.json` and `schemas/harness/discovery.schema.json` validate canonical definitions and per-harness discovery tables offline with `additionalProperties: false`, optional `stability`/`deprecated_in`/`feature_flag`, and `verification_status` ↔ `citations[]` cardinality (`verified`/`partial` require `minItems: 1`, `unsupported` permits optional citations, `unverified` forbids citations; citation objects are validated in pass 2 against `citena`'s exported `citations.schema.json`).

## Transition

- Create `schemas/canonical/discovery.schema.json` and `schemas/harness/discovery.schema.json` referencing `../common.schema.json`.
- Author `canonical/discovery.yaml` with canonical scopes (including `scope.builtin`), placeholders, `root_env_overrides`, `traversal_mode`, `declared_manifest_tier`, `file_format`, `drop_in_dir`, `rule_triggers`, artifact classes, and collision modes.
- Validate `canonical/discovery.yaml` offline with `check-jsonschema` and `yamllint`.
