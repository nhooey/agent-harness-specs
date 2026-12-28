---
state: implemented
observed-commit: fd64a19
needs:
  - Harness specification registry/citations-and-experiment-ledger
touches:
  - experiments/runner/
  - experiments/fixtures/
---

# Isolated harness runner

## Observed state

No `experiments/runner/` driver or `experiments/fixtures/` directory exists in `agent-harness-specs`.
Precedent implementations exist in sibling estate repositories (`agentelegraph/src/bin/mux_e2e/` for `tmux` session control and `agent-plugins-nix/scripts/harness-integration-test.sh` for isolated `$HOME` harness checks).

## Desired state

- `experiments/runner/cli.clj` (Babashka) implements the thin effectful shell and pure core for running declarative experiments defined in `experiments/<domain>/<id>/spec.yaml` (converting YAML 1.2 ↔ JSON via `yq-go` + `cheshire` rather than SnakeYAML 1.1 `clj-yaml`, while `yamllint` and `citena` enforce strict YAML 1.2 with zero anchors, aliases, merge keys, or duplicate keys):
  - **Isolated harness resolution:** resolves `claude`, `agy`, `opencode`, and `codex` from `PATH` (or explicit `--bin <harness>=<path>`) and captures `harness_version` by invoking `--version` inside an isolated temporary `HOME`/`XDG_*`/`CODEX_HOME` directory so version checks never create host `$XDG_DATA_HOME/opencode/log` or `~/.codex` files.
  - **Clean-room environment isolation (`env -i` allowlist):** builds every `tmux` server and child process environment from an explicit minimal allowlist (`PATH`, `TERM`, `LANG`, `LC_ALL`, and temp `HOME`/`XDG_CONFIG_HOME`/`XDG_DATA_HOME`/`XDG_STATE_HOME`/`CODEX_HOME`), explicitly scrubbing `TMUX`, `TMUX_PANE`, `CLAUDECODE`, `CLAUDE_CODE_*`, `ANTHROPIC_*`, `OTEL_*`, `AGY_*`, `CODEX_HOME`, and `OPENCODE_*`, and initializes a fresh workspace Git repo plus a unique `tmux -L agent-harness-exp-<pid>-<rand>` socket.
  - **Per-harness clean-room launch contract:**
    - **Antigravity CLI (`agy`):** sets `AGY_RAW=1` or resolves `agy-unwrapped` directly to bypass `interactive-guard.sh` (preventing host `agentelegraph` broker probes) and `agy-env` (preventing synthetic `.agents/skills.json` and `.git/info/exclude` mutations).
    - **OpenCode (`opencode`):** passes `--standalone` so probes never attach to the operator's shared background daemon.
    - **OpenAI Codex (`codex`):** passes `--no-daemon --no-alt-screen --dangerously-bypass-hook-trust` with an isolated `CODEX_HOME` inside `$TMP_ROOT` so probes avoid the shared daemon, preserve `tmux` scrollback, and bypass interactive temp-repo hook trust prompts.
    - **Claude Code (`claude`):** pre-seeds `$TMP_HOME/.claude.json` from a tracked onboarding/workspace-trust fixture, passes `--ax-screen-reader`, and enforces an explicit macOS Keychain policy distinguishing `zero_llm` (preventing ambient macOS Keychain OAuth pickup) from `--allow-llm`.
  - **Deterministic interaction primitives:** starts the target harness inside a detached `tmux` window with fixed geometry (`120x40`), sends keystrokes (`send-keys`), waits on marker files or `tmux capture-pane -p -J -S -` predicates with configurable timeouts, captures full scrollback pane transcripts and exit codes, and unconditionally executes `tmux -L <sock> kill-server` on exit.
  - **Tier gating:** runs `zero_llm` experiments by default and records `single_turn_llm` experiments as `inconclusive` with `reasons: [{audience: maintainer, text: "requires --allow-llm"}]` unless `--allow-llm` is passed.
- Standalone base fixtures (minimal hook echo scripts, pre-seeded Claude onboarding/workspace-trust fixture, dummy skills, dummy plugins, and workspace configs) live in tracked files under `experiments/fixtures/`.

## Transition

- Review `agentelegraph/src/bin/mux_e2e/` and `agent-plugins-nix/scripts/harness-integration-test.sh` to reuse proven `tmux` socket isolation patterns.
- Create `experiments/fixtures/` with standalone fixture files and `experiments/runner/` with pure spec-loading/planning modules plus thin `tmux`/filesystem shell actions implementing the full per-harness clean-room isolation contract.
- Run an isolation smoke test for each installed harness verifying `--dry-run`, zero host broker hits, zero writes outside `$TMP_ROOT`, clean `zero_llm` startup in `tmux`, and signal-safe `tmux` server teardown.
