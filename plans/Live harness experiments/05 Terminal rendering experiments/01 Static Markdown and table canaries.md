---
state: proposed
observed-commit: d01dc6f
needs:
  - observation-ledger-emitter
  - Harness specification registry/observability-and-transcripts-goal
touches:
  - schemas/common.clj
  - canonical/observability.yaml
  - experiments/fixtures/rendering/
  - experiments/rendering/gfm-table-br-whitespace/
  - experiments/rendering/gfm-table-row-spacing/
  - experiments/rendering/list-gap-and-heading-spacing/
  - sources.yaml
  - harnesses/antigravity-cli/observability.yaml
  - harnesses/claude-code/observability.yaml
  - harnesses/codex/observability.yaml
  - harnesses/grok-build/observability.yaml
  - harnesses/opencode/observability.yaml
---

# Static Markdown and table canaries

## Observed state

Static terminal Markdown rendering quirks observed in Antigravity CLI (`agy 1.6.1+`) — table cell `<br/>` gluing, unseparated table body rows with `\t` tab-padding artifacts, and collapsed list/heading blank lines — have no automated `tmux -L` 3-state canaries or cross-harness comparison matrix across `antigravity-cli`, `claude-code`, `codex`, `grok-build`, and `opencode`.
Live verification on `agy 1.6.1` confirmed that `agy --conversation <id>` cannot replay a synthetic `brain/<id>/.system_generated/logs/transcript.jsonl` alone (`warning: conversation not found` without protobuf/DB state), and `:ahs/DomainSlug` in `schemas/common.clj` omits `"rendering"`.

## Desired state

- `:ahs/DomainSlug` in `schemas/common.clj` includes `"rendering"`, and registry rendering claims live cleanly under extended `canonical/observability.yaml` `ui_surfaces` (or a dedicated `rendering` registry domain) so every `experiments/rendering/<id>/spec.yaml` `canary_targets` entry passes `registry.refs` validation.
- Standalone Markdown fixtures under `experiments/fixtures/rendering/` and declarative `tmux -L` experiments under `experiments/rendering/<id>/` verify three static rendering canaries across `antigravity-cli`, `claude-code`, `codex`, `grok-build`, and `opencode`:
  - **GFM table cell `<br/>` / `<br>` whitespace stripping (`experiments/rendering/gfm-table-br-whitespace/`):** renders deterministic GFM table cells containing `Line one<br/>Line two` and `Alpha<br>Beta`, capturing `tmux capture-pane -p -J -S -` to distinguish silent token gluing (`Line oneLine two`, `AlphaBeta`) from preserved line breaks or inserted whitespace.
  - **GFM table adjacent body-row spacing and `\t` tab padding (`experiments/rendering/gfm-table-row-spacing/`):** renders multi-row GFM tables containing narrow and numeric columns (both raw and padded with blank spacer rows `| | |`), asserting whether adjacent body rows display a horizontal divider and whether literal `\t` characters or misaligned tab padding appear in captured pane text.
  - **Multi-line list-item gap and list-to-heading blank-line collapse (`experiments/rendering/list-gap-and-heading-spacing/`):** renders multi-line list items separated by standard blank lines vs. indented `U+2800` (`⠀`) spacers, followed by an ATX `##` heading, asserting whether vertical spacing holds between multi-line items and across list-to-heading transitions.
- Each experiment emits a version-stamped `results.yaml` ledger validated in two passes against `<citena-schemas>/ledger.schema.json` and `schemas/experiment-details.schema.json` (recording `confirmed` when a quirk reproduces, `changed` when an upstream renderer fix retires the workaround, or `inconclusive` when `--allow-llm` is omitted or a binary is absent), registers public `citena.ExperimentWitness` entries in repo-root `sources.yaml`, and backfills `source_id` citations into the target `harnesses/*/*.yaml` leaves.

Per-harness replay paths minimize model spend by preferring verified `zero_llm` local session replay before falling back to `--allow-llm` verbatim-echo fixture turns:

| Harness | Zero-LLM replay candidate | Fallback when zero-LLM replay is unsupported |
| --- | --- | --- |
| `antigravity-cli` | Unsupported on `agy 1.6.1+` (`agy --conversation <id>` exits with `warning: conversation not found` on synthetic `transcript.jsonl` alone without protobuf/DB state) | `--allow-llm` verbatim-echo fixture turn using a fast, low-cost model (such as `Gemini Helium (Low)`) in a clean-room `tmux -L` session |
| `claude-code` | Synthetic JSONL session under isolated `$TMP_HOME/.claude/projects/` replayed via `claude --resume` | `--allow-llm` verbatim-echo fixture turn if `--resume` rejects synthetic JSONL |
| `codex` | Synthetic rollout replay under isolated `$CODEX_HOME` (`codex resume`) | `--allow-llm` verbatim-echo fixture turn if rollout replay requires extra session state |
| `grok-build` | Synthetic session directory (`updates.jsonl` and `summary.json`) under isolated `$GROK_HOME/sessions/` | `--allow-llm` verbatim-echo fixture turn when `grok` is installed and local replay rejects synthetic fixtures |
| `opencode` | Synthetic SQLite session database under isolated `$XDG_DATA_HOME/opencode/` launched with `opencode --standalone` | `--allow-llm` verbatim-echo fixture turn if standalone TUI requires additional session tables |

### Check

- `check-jsonschema --schemafile schemas/experiment-spec.schema.json experiments/rendering/*/spec.yaml`, `check-jsonschema --schemafile <citena-schemas>/ledger.schema.json experiments/rendering/*/results.yaml`, pass-2 `.details` validation against `schemas/experiment-details.schema.json`, and `nix flake check` exit `0`.
- `bb -m cli --root . --dry-run` validates all three static rendering `spec.yaml` definitions and detects installed harness versions inside isolated temporary homes with zero writes outside `$TMP_ROOT`.
- Executed probes produce scrubbed cross-harness comparison entries in `experiments/rendering/<id>/results.yaml` that pass `citena verify --strict --public-only`.

## Transition

1. Add `"rendering"` to `:ahs/DomainSlug` in `schemas/common.clj` and record terminal-rendering claims under `canonical/observability.yaml` and `harnesses/*/observability.yaml` (or introduce a dedicated `rendering` registry domain) so `canary_targets` satisfy `registry.refs`.
2. Author standalone raw and workaround-guarded Markdown fixtures under `experiments/fixtures/rendering/` and verify which of `claude-code`, `codex`, `grok-build`, and `opencode` support deterministic `zero_llm` local session replay in clean-room `tmux -L` sessions.
3. Author `spec.yaml` definitions under `experiments/rendering/gfm-table-br-whitespace/`, `experiments/rendering/gfm-table-row-spacing/`, and `experiments/rendering/list-gap-and-heading-spacing/` with `pane_regex` assertions detecting token gluing, missing row dividers, literal `\t` padding, and collapsed list or heading gaps.
4. Run the probes across installed harnesses (using `--allow-llm` verbatim-echo turns with a fast, low-cost model such as `Gemini Helium (Low)` for `antigravity-cli`), commit scrubbed `results.yaml` ledgers and `sources.yaml` experiment witnesses, backfill harness citations, and verify `nix flake check` exits `0`.
