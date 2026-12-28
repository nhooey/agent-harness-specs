---
state: implemented
needs:
  - isolated-harness-runner
  - observation-ledger-emitter
---

# Tmux test harness

## Observed state

No executable experiment runner, isolated `tmux` driver, standalone fixture tree, or `results.yaml` ledger emitter exists in the repository.

## Non-goals

- Domain-specific experiment specs and assertions belong to sibling domains (`02 Hook and tool experiments`, `03 Discovery and plugin experiments`, `04 Enforcement and transcript experiments`).
- Defining `schemas/experiment-spec.schema.json`, `schemas/experiment-details.schema.json`, and wiring `citena`'s exported `ledger.schema.json` belongs to [01 Foundation/04 Citations and experiment ledger](../../Harness%20specification%20registry/01%20Foundation/04%20Citations%20and%20experiment%20ledger.md).

## Rabbit holes

> [!WARNING]
> Always trap signals (`INT`, `TERM`, `EXIT`) to tear down the isolated `tmux -L <socket>` server and remove temporary directories, and never share a `tmux` socket name across concurrent runs.

- Do not rely on fixed `sleep` durations to wait for harness startup or hook completion; synchronize on deterministic marker files written by fixture hooks or bounded `tmux capture-pane -p -J -S -` polling.
- Do not invoke ambient host harness wrappers or daemons (`agy`'s `interactive-guard.sh`/`agy-env`, `opencode` shared daemon, `codex` shared daemon) or leak parent `TMUX`/`CLAUDECODE`/`OTEL_*` variables into experiments.
- Do not copy secrets or full user `$HOME` directories into temp homes; forward only the minimal documented credential file, env var, or explicit Keychain policy required for `--allow-llm` runs.

## Subsystem contract

`01 Tmux test harness` separates the effectful `tmux`/filesystem clean-room isolation driver from the pure observation-ledger evaluator and YAML emitter so every domain probe suite reuses one deterministic harness and 3-state canary format.

## Desired state

- `experiments/runner/` provides a Babashka CLI driving isolated `tmux -L` sessions across `claude`, `agy`, `opencode`, and `codex` with `env -i` allowlists, per-harness clean-room launch flags, isolated `--version` detection, `--dry-run`, `--harness`, `--domain`, and `--allow-llm` flags, and guaranteed teardown.
- Standalone fixture templates live under `experiments/fixtures/` (no inline heredoc fixtures inside runner code).
- The observation ledger emitter evaluates `release_range`-gated assertions into 3-state verdicts (`confirmed`, `changed`, `inconclusive`), computes UTF-8 normalized byte SHA-256 `artifact_hashes` (`sha256:<lowercase-hex>`), records structured `reasons: [{audience, text}]`, and writes deterministic YAML 1.2 `experiments/<domain>/<id>/results.yaml` records validated against `citena`'s exported `ledger.schema.json` and `schemas/experiment-details.schema.json`.

### Check

- Running the runner with `--dry-run` discovers installed harness binaries inside isolated temp directories, prints resolved versions without mutating host `$HOME`/`$XDG_*`/`~/.codex`, and validates all `experiments/*/*/spec.yaml` definitions without starting `tmux` or invoking models.
- Running a minimal isolation smoke experiment for each installed harness verifies zero host broker hits, zero writes outside `$TMP_ROOT`, clean `tmux -L <sock> kill-server` teardown, and a schema-valid `results.yaml` entry.
