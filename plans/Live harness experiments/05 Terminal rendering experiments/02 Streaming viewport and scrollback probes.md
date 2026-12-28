---
state: proposed
observed-commit: d01dc6f
needs:
  - observation-ledger-emitter
  - static-markdown-and-table-canaries
touches:
  - schemas/canonical.clj
  - experiments/runner/cli.clj
  - experiments/fixtures/rendering/
  - experiments/rendering/scrollback-vs-alt-screen/
  - experiments/rendering/streaming-viewport-regressions/
  - sources.yaml
  - harnesses/antigravity-cli/observability.yaml
  - harnesses/claude-code/observability.yaml
  - harnesses/codex/observability.yaml
  - harnesses/grok-build/observability.yaml
  - harnesses/opencode/observability.yaml
---

# Streaming viewport and scrollback probes

## Observed state

`experiments/runner/cli.clj` hardcodes a single `tmux` window geometry (`120x40`) and captures plain pane scrollback without recording raw alternate-screen escape sequences (`\x1b[?1049h`) or sweeping multiple viewport sizes.
Long live-streaming turns in Antigravity CLI (`agy 1.6.1+`) exhibited `paragraph → heading → list` blank-line collapse and a vanishing second GFM table, whereas a `140x80` static replay in `agy 1.6.1` rendered cleanly, leaving the exact viewport-height and streaming-flush trigger conditions unisolated for upstream `/feedback` reports.

## Desired state

- `:ahs/ExperimentProbe` in `schemas/canonical.clj` and `run-in-isolated-tmux!` in `experiments/runner/cli.clj` accept optional declarative `tmux` geometry parameters (`cols` and `rows` forwarded to `tmux new-session -x <cols> -y <rows>`) and optional raw PTY escape capture (`tmux pipe-pane`) alongside `tmux capture-pane -p -J -S -`.
- Standalone fixtures under `experiments/fixtures/rendering/` and declarative `tmux -L` experiments under `experiments/rendering/` verify buffer semantics and viewport-sensitive streaming regressions across `antigravity-cli`, `claude-code`, `codex`, `grok-build`, and `opencode`:
  - **Scrollback vs. alternate-screen canary (`experiments/rendering/scrollback-vs-alt-screen/`):** captures raw PTY escape streams and post-turn `tmux capture-pane -p -J -S -` output over a multi-screen turn to assert whether completed replies commit to normal terminal scrollback or remain inside alternate screen (`\x1b[?1049h` / `\x1b[?1049l`).
  - **Streaming viewport regression matrix (`experiments/rendering/streaming-viewport-regressions/`):** runs deterministic long-turn fixtures combining a `paragraph → heading → list` transition with two consecutive GFM tables across a parameterized `tmux -L` geometry matrix (using `--allow-llm` verbatim-echo turns with a fast, low-cost model such as `Gemini Helium (Low)` for `antigravity-cli`) to isolate the minimal viewport height and streaming-flush cadence that reproduce blank-line collapse or a vanishing second table.
- Every probe emits scrubbed, UTF-8 normalized byte SHA-256 `artifact_hashes` and 3-state verdicts (`confirmed`, `changed`, `inconclusive`) in `experiments/rendering/<id>/results.yaml`, isolates a minimal clean-room reproducer (exact geometry, fixture Markdown, launch flags, and captured pane diff) ready for upstream `/feedback` reports, registers public `citena.ExperimentWitness` entries in `sources.yaml`, and backfills matching `source_id` citations into `harnesses/*/*.yaml`.

The streaming viewport matrix sweeps five `tmux -L` geometries to isolate wrapping vs. vertical flush regressions:

| Geometry (`cols x rows`) | Probe role |
| --- | --- |
| `80x35` | Narrow short viewport stressing table wrapping and frequent streaming flushes |
| `80x40` | Narrow standard viewport matching common split-pane terminal height |
| `120x40` | Clean-room runner baseline geometry |
| `140x35` | Wide short viewport isolating vertical-height flush bugs without horizontal table wrapping |
| `140x80` | Tall wide control geometry where `agy 1.6.1` static replay rendered cleanly |

### Check

- Pure Babashka unit tests in `test/experiments_runner_test.clj` (`bb -m experiments-runner-test`) verify declarative `tmux` `-x`/`-y` geometry forwarding and alternate-screen escape detection (`\x1b[?1049h`) offline without invoking live harnesses.
- `check-jsonschema --schemafile schemas/experiment-spec.schema.json experiments/rendering/*/spec.yaml`, `check-jsonschema --schemafile <citena-schemas>/ledger.schema.json experiments/rendering/*/results.yaml`, pass-2 `.details` validation against `schemas/experiment-details.schema.json`, and `nix flake check` exit `0`.
- Running `experiments/rendering/streaming-viewport-regressions/` across `80x35`, `80x40`, `120x40`, `140x35`, and `140x80` leaves zero stray `tmux` servers, scrubs all temporary paths, and writes schema-valid `results.yaml` entries passing `citena verify --strict --public-only`.

## Transition

1. Extend `:ahs/ExperimentProbe` in `schemas/canonical.clj` and `run-in-isolated-tmux!` in `experiments/runner/cli.clj` to support optional `cols`/`rows` pane geometry and raw PTY escape capture (`tmux pipe-pane`), adding pure unit tests in `test/experiments_runner_test.clj`.
2. Author multi-screen scrollback fixtures and long-turn streaming fixtures (`paragraph → heading → list` plus two consecutive GFM tables) under `experiments/fixtures/rendering/`.
3. Author `spec.yaml` definitions under `experiments/rendering/scrollback-vs-alt-screen/` and `experiments/rendering/streaming-viewport-regressions/` covering the five-geometry matrix (`80x35`, `80x40`, `120x40`, `140x35`, `140x80`) with deterministic scrollback, alternate-screen, heading-gap, and second-table assertions.
4. Execute the probes across installed harnesses (contrasting `140x80` against shorter live-streaming viewports on `antigravity-cli`), isolate minimal upstream `/feedback` reproducers, commit scrubbed `results.yaml` ledgers and `sources.yaml` witnesses, backfill harness citations, and confirm `nix flake check` exits `0`.
