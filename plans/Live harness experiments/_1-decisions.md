# Live harness experiments — architectural decisions

Trade-offs and rejected alternatives shaping the `tmux`-driven experiment runner, language choice, containment model, and observation ledger contract.

## 1. Isolated `tmux` PTY driver vs. headless CLI flags only

**Decision:** drive interactive harness sessions inside an isolated `tmux -L <unique-socket>` server (`new-session -d`, `send-keys`, `capture-pane -p -J -S -`, sentinel files, and guaranteed `kill-server` cleanup), falling back to direct non-TTY execution only for pure validation subcommands (such as `claude plugin validate` or `agy plugin validate`).

| Option | Strengths | Concrete constraint that accepts or rejects it |
| --- | --- | --- |
| **Isolated `tmux -L` server + sentinel files** *(selected)* | Allocates a real PTY required by interactive permission prompts (`force_ask`, `ask`), `Stop` veto loops, slash commands, `/compact`, and statuslines; lets maintainers attach live (`tmux -L <sock> attach`) when debugging a failing probe; reuses proven local estate patterns (`agentelegraph` `mux_e2e`) | Requires `tmux` on `PATH` (provisioned by `flake.nix`) and careful synchronization via marker files/pane matchers instead of `sleep` |
| **Non-interactive headless flags (`-p` / `--print`) only** | Simpler subprocess stdout capture | Rejected: bypasses interactive TTY surfaces (permission dialogs, slash-command expansion, interactive `/compact`, `statusLine`, TUI events), leaving key spec claims untestable |
| **Custom `pty` / `expect` / `script(1)` wrapper** | Avoids `tmux` dependency | Rejected: reinvents terminal emulation, screen-buffer inspection, and live attach debugging already solved natively by `tmux` |

## 2. Runner language: Babashka (`bb`) vs. Rust vs. POSIX `sh`

**Decision:** implement the experiment orchestrator in **Babashka** (`experiments/runner/`), invoking `tmux`, `yq` (`yq-go` for YAML 1.2 Core Schema ↔ JSON conversion—explicitly excluding Babashka's built-in SnakeYAML 1.1 `clj-yaml`), and target harness CLIs as thin effectful shell steps while keeping experiment planning, assertion matching, UTF-8 byte artifact hashing, and `results.yaml` ledger merges in pure functional Clojure; strict YAML 1.2 syntax (forbidding anchors, aliases, merge keys, and duplicate keys) is enforced by `yamllint` and `citena`.

| Option | Strengths | Concrete constraint that accepts or rejects it |
| --- | --- | --- |
| **Babashka (`bb`) + `yq-go` + `yamllint`/`citena`** *(selected)* | Matches `design-hygiene` language choice for scripts and orchestration glue; fast startup, built-in `cheshire` JSON, zero compile cycle when iterating on probes; `yq-go` avoids SnakeYAML 1.1 (`clj-yaml`) ISO-date and `on`/`no` boolean coercions while `yamllint` and `citena` enforce strict YAML 1.2 (since `yq-go` expands anchors and keeps last duplicate keys); UTF-8 normalized byte SHA-256 hashing avoids false RFC 8785 JCS parity claims over `cheshire` | Requires `bb`, `yq-go`, `yamllint`, and `citena` (all provisioned by `flake.nix` in `01 Foundation`) |
| **Rust (`Cargo.toml` workspace)** | Single static binary, matches `agentelegraph` `mux_e2e` | Rejected for this repo's initial experiment runner: introduces heavy Cargo build/lock overhead into a spec-first repository whose runner is orchestration glue over `tmux`, files, and YAML |
| **Bash / `bats`** | Ubiquitous shell test runner (`agent-plugins-nix/scripts/harness-integration-test.sh`) | Rejected as sole orchestrator: structured YAML/JSON ledger manipulation, SQLite/JSONL transcript assertions, and nested hashing quickly become fragile in Bash |

## 3. Out-of-band execution + versioned `results.yaml` ledger (3-state canaries)

**Decision:** keep experiment execution strictly out-of-band (never invoked inside sandboxed offline checks), recording every run in `experiments/<domain>/<id>/results.yaml` (`{schema_version: 1, ledger_id?, description?, entries: [...]}`) with 3-state canary outcomes (`confirmed`, `changed`, `inconclusive`), structured `reasons: [{audience, text}]`, and `release_range` assertion gating keyed by `(harness, harness_version)`.

| Option | Strengths | Concrete constraint that accepts or rejects it |
| --- | --- | --- |
| **Out-of-band execution updating committed `results.yaml` ledger** *(selected)* | Preserves offline, deterministic schema/citation verification (matching `xtdb-skills` `releases.edn` and `citena`'s clockless default / `--as-of ISO` ledger verification); records historical `release_range` (`since`/`changed_in`/`differs_in`/`fails_in`); emits `inconclusive` (`version_out_of_range`) when local binary versions lag docs rather than tripping false `changed` canaries | Ledgers require re-running probes when bumping `verified_local_version` |
| **Run live harness experiments inside CI / `nix flake check`** | Always live | Rejected: incompatible with Nix sandbox isolation (no network, no user auth tokens, unfree CLIs) and non-deterministic LLM latency/cost |
| **Binary pass/fail assertions without `inconclusive` state** | Simpler exit codes | Rejected: missing binaries, version skew, expired auth tokens, or API timeouts would look identical to upstream behavior changes, breaking workaround retirement canaries |

## 4. Clean-room isolation and LLM spend containment

**Decision:** provision every experiment in a fresh `mktemp -d` directory with `env -i` scrubbed environment allowlists, isolated `HOME`, `XDG_CONFIG_HOME`, `XDG_DATA_HOME`, `XDG_STATE_HOME`, `CODEX_HOME`, and workspace git repo, per-harness wrapper/daemon bypasses (`AGY_RAW=1` / `agy-unwrapped`, `opencode --standalone`, `codex --no-daemon --no-alt-screen --dangerously-bypass-hook-trust`, pre-seeded `$TMP_HOME/.claude.json` + `--ax-screen-reader` + explicit macOS Keychain policy), and `--allow-llm` gating for `tier: single_turn_llm` probes.

| Option | Strengths | Concrete constraint that accepts or rejects it |
| --- | --- | --- |
| **Full clean-room isolation + per-harness daemon/wrapper bypass + `--allow-llm` gating** *(selected)* | Prevents host `agentelegraph` broker probes, `agy-env` `.agents/skills.json` mutation, shared `opencode`/`codex` daemon reuse, Claude Code onboarding/Keychain leaks, and parent `TMUX`/`CLAUDECODE`/`OTEL_*` leakage; zero accidental API spend | Requires explicit per-harness launch profiles and minimal credential-forwarding policies for `single_turn_llm` probes |
| **Reuse host `$HOME` or default harness wrappers** | Automatically inherits login state | Rejected: leaks personal skills, hooks, rules, plugins, and wrapper-generated files into experiments, invalidating clean-room observations and risking mutation of real user state |
