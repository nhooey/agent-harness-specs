---
state: proposed
needs:
  - discovery-and-symlink-probes
  - plugin-loading-probes
---

# Discovery and plugin experiments

## Observed state

Discovery scope precedence, symlink tolerance, and plugin packaging constraints are checked partially in `agent-plugins-nix/scripts/harness-integration-test.sh` for plugin validation, while no unified `tmux` experiment suite verifies discovery precedence, symlink/Nix-store resolution, mid-session reload, and live plugin activation against `harnesses/*/discovery.yaml` and `harnesses/*/plugins.yaml`.

## Non-goals

- Hook runtime payloads belong to [02 Hook and tool experiments](../02%20Hook%20and%20tool%20experiments/_0-overview.md).
- Building production Nix plugin derivations or Home Manager modules belongs to `agent-plugins-nix` and `agent-skills-nix`.

## Rabbit holes

> [!WARNING]
> Do not test Nix-store read-only behavior using writable temp files; make fixture store targets explicitly `chmod -R a-w` (or symlink to a real read-only `/nix/store` fixture) so read-only tolerance is genuinely exercised.

- Keep discovery and plugin probes in `tier: zero_llm` wherever CLI inspection, startup hook snapshots, or `plugin validate` subcommands suffice, reserving `single_turn_llm` only for claims that cannot be observed without starting a turn.

## Subsystem contract

`03 Discovery and plugin experiments` separates filesystem discovery/precedence/symlink probes from packaged plugin manifest and activation probes so `agent-skills-nix` and `agent-plugins-nix` both receive independently verifiable `results.yaml` ledgers and `sources.yaml` experiment witnesses.

## Desired state

- Two-level declarative experiments under `experiments/discovery/<id>/` and `experiments/plugins/<id>/` verify scope precedence collisions, symlink and read-only path handling, startup vs. mid-session reload, plugin validation commands, and live plugin hook/skill/MCP activation inside isolated `tmux` sessions.
- Every experiment records a schema-valid `results.yaml` ledger, registers a `citena.ExperimentWitness` entry in repo-root `sources.yaml`, and backfills matching `source_id` citations into `harnesses/*/discovery.yaml` and `harnesses/*/plugins.yaml`.

### Check

- `check-jsonschema --schemafile schemas/experiment-spec.schema.json experiments/discovery/*/spec.yaml experiments/plugins/*/spec.yaml`, `check-jsonschema --schemafile <citena-schemas>/ledger.schema.json experiments/discovery/*/results.yaml experiments/plugins/*/results.yaml`, pass-2 `.details` validation against `schemas/experiment-details.schema.json`, and `nix flake check` all exit `0`.
- Zero-LLM discovery and plugin validation probes pass offline without `--allow-llm`.
