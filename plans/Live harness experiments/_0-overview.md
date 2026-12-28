---
state: proposed
needs:
  - tmux-test-harness-goal
  - hook-and-tool-experiments-goal
  - discovery-and-plugin-experiments-goal
  - enforcement-and-transcript-experiments-goal
  - terminal-rendering-experiments-goal
---

# Live harness experiments

Out-of-band `tmux`-driven integration harness, isolated per-harness fixtures, domain probe suites, and 3-state observation ledgers (`experiments/<domain>/<id>/results.yaml`) that verify undocumented behaviors and backfill `citena.ExperimentWitness` citations into `sources.yaml` and `harnesses/*/*.yaml`.

## Observed state

Undocumented harness quirks (such as Antigravity CLI omitting `<skills>` and `<user_rules>` from `transcript_full.jsonl`, blind `PostToolUse` `overwriteResult`, `PreToolUse` `force_ask` cache bypass, and Claude Code `permissions.deny` compound-shell bypasses) were observed manually and recorded in prose inside [`docs/research/`](../../docs/research/).
Sibling repositories (`agentelegraph` `src/bin/mux_e2e/` and `check_agy_workarounds/`, `agent-plugins-nix` `scripts/harness-integration-test.sh`) demonstrate isolated CLI and `tmux` harness testing, while no executable experiment runner or committed observation ledger exists in `agent-harness-specs`.

## Non-goals

- Authoring canonical schemas, initial `git_span`/`web_doc`/`local_cli` witness catalogs, or initial domain YAML specifications belongs to [Harness specification registry](../Harness%20specification%20registry/_0-overview.md); this plan produces executable verification probes, versioned `experiments/<domain>/<id>/results.yaml` ledgers, and verified `citena.ExperimentWitness` backfills into `sources.yaml` and `harnesses/*/*.yaml`.
- Running live interactive `tmux` sessions or hitting live model APIs inside sandboxed offline checks is out of scope; experiments run explicitly out-of-band and commit deterministic observation ledgers validated offline.
- Replacing upstream harness test suites or benchmarking model intelligence is out of scope; every experiment probes a single concrete behavioral claim in `harnesses/*/*.yaml`.

## Rabbit holes

> [!WARNING]
> Never run harness experiments against the operator's real `$HOME`, `$XDG_CONFIG_HOME`, `$XDG_DATA_HOME`, `$CODEX_HOME`, or default `tmux` server; every run must isolate its own `tmux -L <socket>`, `env -i` allowlist, temporary workspace, and temporary home directory so live tests cannot corrupt personal settings, skills, host daemons, or running sessions.

- Do not inline fixture scripts, hook configs, or plugins as heredocs inside runner source code; store every fixture as a standalone tracked file under `experiments/fixtures/` per `design-hygiene`.
- Do not let LLM-invoking probes run implicitly without an explicit opt-in flag (`--allow-llm`), and keep each probe to minimal token budgets (preferring zero-LLM CLI/startup probes where possible and single-turn deterministic tool prompts where an LLM turn is required).
- Do not hardcode fragile sleep delays when driving `tmux`; wait on deterministic pane/file sentinels (hook output marker files, `tmux capture-pane -p -J -S -` readiness regexes, and bounded timeouts).

## Architecture and domain split

This plan builds a reusable `tmux`-driven experiment framework and five domain-aligned probe suites whose two-level observation ledgers (`experiments/<domain>/<id>/results.yaml`) back verified `citena.ExperimentWitness` entries in repo-root `sources.yaml` and `source_id` citations in `harnesses/*/*.yaml`, acting as 3-state upstream workaround retirement canaries:

- **[01 Tmux test harness](01%20Tmux%20test%20harness/_0-overview.md):** isolated `tmux -L` session driver with per-harness clean-room isolation (`env -i` scrubbing, `AGY_RAW=1`/`agy-unwrapped`, `opencode --standalone`, `codex --no-daemon --no-alt-screen --dangerously-bypass-hook-trust`, pre-seeded `$TMP_HOME/.claude.json` + `--ax-screen-reader` + macOS Keychain policy), standalone fixture loader, isolated `--version` detector, and YAML 1.2 `results.yaml` observation ledger emitter with `release_range` gating validated against `citena`'s exported `ledger.schema.json` and `schemas/experiment-details.schema.json`.
- **[02 Hook and tool experiments](02%20Hook%20and%20tool%20experiments/_0-overview.md):** live `tmux` probes under `experiments/tools/<id>/` and `experiments/lifecycle/<id>/` verifying native tool names/arguments, `PreToolUse` (`allow`/`deny`/`ask`/`force_ask`/`mutate`), `PostToolUse` blind vs. read-modify-write behavior, fail-open/closed hook policies, `SessionStart` injection, `Stop` veto loops, and slash-command/compaction hooks.
- **[03 Discovery and plugin experiments](03%20Discovery%20and%20plugin%20experiments/_0-overview.md):** live probes under `experiments/discovery/<id>/` and `experiments/plugins/<id>/` verifying scope precedence shadowing, symlink/Nix-store resolution, startup vs. mid-session reload, and real plugin validation and loading inside isolated `tmux` sessions.
- **[04 Enforcement and transcript experiments](04%20Enforcement%20and%20transcript%20experiments/_0-overview.md):** live probes under `experiments/permissions-sandbox/<id>/` and `experiments/observability/<id>/` verifying native permission bypass boundaries, `BypassSandbox`, OS sandbox limits, OTel/CLI-log/`statusLine` output, on-disk JSONL/SQLite transcript persistence, symlink realpaths, and `/compact` survival.
- **[05 Terminal rendering experiments](05%20Terminal%20rendering%20experiments/_0-overview.md):** live `tmux -L` probes under `experiments/rendering/<id>/` verifying static terminal Markdown and GFM table rendering quirks, scrollback vs. alternate-screen capture, and parameterized viewport-height streaming regressions across `antigravity-cli`, `claude-code`, `codex`, `grok-build`, and `opencode` as 3-state workaround retirement canaries and reproducible upstream `/feedback` proofs.

```mermaid
flowchart LR
  reg["Harness specification registry (schemas & domains)"]
  runner["01 Tmux test harness"]
  hooks["02 Hook and tool experiments"]
  disc["03 Discovery and plugin experiments"]
  trans["04 Enforcement and transcript experiments"]
  render["05 Terminal rendering experiments"]

  reg --> runner
  runner --> hooks
  runner --> disc
  runner --> trans
  runner --> render
```

See [`_1-decisions.md`](_1-decisions.md) for `tmux` driver, runner language, isolation, and 3-state canary trade-offs.

## Desired state

- An isolated `tmux`-based experiment runner (`experiments/runner/`) drives Claude Code (`claude`), Antigravity CLI (`agy`), OpenCode (`opencode`), OpenAI Codex (`codex`), and Grok Build (`grok`) against two-level standalone declarative experiments under `experiments/<domain>/<id>/spec.yaml`.
- Each experiment emits a 3-state verdict (`confirmed`, `changed`, `inconclusive`) and updates `experiments/<domain>/<id>/results.yaml` (`{schema_version: 1, ledger_id?, description?, entries: [...]}` in strict YAML 1.2 Core Schema, never SnakeYAML 1.1 `clj-yaml`) with `observed_at` (ISO-8601 string), `outcome`, UTF-8 normalized byte SHA-256 `artifact_hashes` (`sha256:<lowercase-hex>`), optional `reasons` (`[{audience, text}]`), optional `max_age_days`, optional `release_range` (`since`, `changed_in`, `differs_in`, `fails_in`), optional `witness_ids`, and harness `details` (`harness`, `harness_version`, `tier`, `canary_target`) conforming to `citena`'s exported `ledger.schema.json` and `schemas/experiment-details.schema.json`.
- Key undocumented quirks and upstream gaps across all six specification domains and terminal rendering surfaces have verified `citena.ExperimentWitness` entries in repo-root `sources.yaml` and `source_id` citations in `harnesses/*/*.yaml`, turning spec drift and upstream bug fixes into mechanical canary detections and reproducible upstream `/feedback` proofs.
- Running zero-LLM structural probes works offline with zero model spend, while LLM-turn probes are explicitly gated behind `--allow-llm` with deterministic sentinel waits and automatic `tmux` server teardown.

### Check

- `check-jsonschema --schemafile schemas/experiment-spec.schema.json experiments/*/*/spec.yaml`, `check-jsonschema --schemafile <citena-schemas>/ledger.schema.json experiments/*/*/results.yaml`, pass-2 `.details` validation against `schemas/experiment-details.schema.json`, `yamllint`, and `citena verify --sources sources.yaml --citations <extracted> --watch watch.yaml` all exit `0`.
- Zero-LLM probes (startup, discovery, plugin validation, help/config inspection) pass reproducibly against installed harness binaries in isolated `tmux` servers leaving zero stray `tmux` sessions, zero host broker hits, and zero writes outside `$TMP_ROOT`.
- Running any probe with `--dry-run` validates fixtures, resolves target harness binaries and versions inside isolated temp directories, and confirms every `citena.ExperimentWitness` `experiment_id` in `sources.yaml` maps to a defined `experiments/<domain>/<id>/spec.yaml`.
