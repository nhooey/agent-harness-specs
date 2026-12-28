---
state: proposed
needs:
  - static-markdown-and-table-canaries
  - streaming-viewport-and-scrollback-probes
---

# Terminal rendering experiments

## Observed state

Terminal Markdown rendering quirks and viewport bugs are empirically observed per-harness behaviors (just like hook, discovery, and transcript quirks) with no automated `tmux -L` canary suite or versioned `results.yaml` observation ledgers in `agent-harness-specs`.
Live observation on Antigravity CLI (`agy 1.6.1+`) surfaced four concrete rendering regressions and quirks lacking 3-state canaries:

- **GFM table cell `<br/>` / `<br>` whitespace stripping:** `<br/>` and `<br>` inside table cells are stripped without inserting whitespace, gluing adjacent words (`Line one<br/>Line two` → `Line oneLine two`).
- **GFM table adjacent body rows and `\t` tab padding:** adjacent body rows render with no horizontal separator unless padded with blank spacer rows (`| | |`), alongside literal `\t` tab-padding quirks in narrow or numeric columns.
- **Multi-line list-item gap and list-to-heading collapse:** blank lines separating multi-line list items collapse unless guarded by an indented `U+2800` (`⠀`) spacer, and list-to-heading transitions can lose vertical spacing.
- **Scrollback vs. alternate-screen and live-streaming viewport regressions:** long live-streaming turns exhibited `paragraph → heading → list` blank-line collapse and a vanishing second GFM table, whereas a `140x80` static replay in `agy 1.6.1` rendered cleanly and shorter live-streaming viewports remain unisolated.

Live probing on `agy 1.6.1` also confirmed that `agy --conversation <id>` cannot replay a synthetic `brain/<id>/.system_generated/logs/transcript.jsonl` file alone (`warning: conversation not found` without matching protobuf/DB state), and `:ahs/DomainSlug` in `schemas/common.clj` omits `"rendering"`.

## Non-goals

- Harness-specific Markdown formatting workarounds, prompt rules, and terminal-width skills belong to downstream skill repositories; this domain owns only empirical 3-state observation ledgers (`experiments/rendering/<id>/results.yaml`) acting as workaround retirement canaries and reproducible upstream `/feedback` proofs.
- OTel telemetry, CLI logs, on-disk transcript persistence, and `/compact` retention belong to [04 Enforcement and transcript experiments](../04%20Enforcement%20and%20transcript%20experiments/_0-overview.md).
- Evaluating model prose quality, color themes, or desktop GUI renderers is out of scope; every probe tests deterministic terminal PTY output observable via `tmux capture-pane -p -J -S -` and raw escape-sequence logs.

## Rabbit holes

> [!WARNING]
> Do not synthesize standalone `brain/<id>/.system_generated/logs/transcript.jsonl` files expecting `agy --conversation <id>` to render them; `agy 1.6.1` fails with `warning: conversation not found` because conversation lookup requires protobuf/DB state, so Antigravity CLI rendering probes must use `--allow-llm` verbatim-echo fixture turns with a fast, low-cost model (such as `Gemini Helium (Low)`) inside clean-room `tmux -L` sessions.

- Do not fold workaround characters (such as indented `U+2800` `⠀` spacers or blank spacer rows `| | |`) into baseline raw fixtures; keep raw fixtures and workaround-guarded fixtures separate so 3-state canaries flip cleanly to `changed` once an upstream fix lands.
- Do not conflate alternate-screen (`\x1b[?1049h`) snapshots with committed normal terminal scrollback (`tmux capture-pane -p -J -S -`), and do not treat a `140x80` static-replay pass as evidence against live-streaming regressions on shorter viewports.

## Subsystem contract

`05 Terminal rendering experiments` tracks cross-harness terminal Markdown rendering behaviors across `antigravity-cli`, `claude-code`, `codex`, `grok-build`, and `opencode` in `agent-harness-specs` because empirical per-harness rendering bugs belong in the same public-staged `tmux -L` 3-state ledger registry as hook and transcript quirks, serving both as reproducible upstream `/feedback` proofs and as retirement canaries for harness-specific formatting workarounds.
Landing the first `experiments/rendering/` leaf adds `"rendering"` to `:ahs/DomainSlug` in `schemas/common.clj` and either extends `canonical/observability.yaml` (`ui_surfaces` and rendering claims in `harnesses/*/observability.yaml`) or introduces a dedicated `rendering` registry domain so `canary_targets` and `registry.refs` stay closed and offline-validated.

```mermaid
flowchart LR
  fix["Standalone Markdown fixtures (experiments/fixtures/rendering/)"]
  replay["Per-harness replay (zero_llm transcript replay or --allow-llm echo)"]
  static["01 Static Markdown and table canaries"]
  stream["02 Streaming viewport and scrollback probes"]
  ledger["experiments/rendering/ results.yaml (3-state canary and /feedback proof)"]

  fix --> replay
  replay --> static
  static --> stream
  static --> ledger
  stream --> ledger
```

### Leaf split

- [`01 Static Markdown and table canaries.md`](01%20Static%20Markdown%20and%20table%20canaries.md): schema registration (`"rendering"` in `:ahs/DomainSlug`), per-harness zero-LLM replay audit vs. `--allow-llm` verbatim echo, and deterministic fixtures for `<br/>` gluing, GFM table row dividers and `\t` padding, multi-line list gaps, and list-to-heading spacing.
- [`02 Streaming viewport and scrollback probes.md`](02%20Streaming%20viewport%20and%20scrollback%20probes.md): parameterized `tmux -L` geometry matrix (`80x35`, `80x40`, `120x40`, `140x35`, `140x80`), normal scrollback vs. alternate-screen (`\x1b[?1049h`) detection, and minimal live-streaming reproducers for blank-line collapse and vanishing second GFM table bugs suitable for upstream `/feedback` reports.

## Desired state

- Two-level declarative `tmux -L` experiments under `experiments/rendering/<id>/` verify static Markdown and GFM table quirks, scrollback vs. alternate-screen semantics, and viewport-sensitive streaming regressions across `antigravity-cli`, `claude-code`, `codex`, `grok-build`, and `opencode`.
- Each harness runs through the lowest-cost deterministic replay path it supports, checking zero-LLM local session replay for `claude-code`, `codex`, `grok-build`, and `opencode` while using `--allow-llm` verbatim-echo fixture turns with a fast, low-cost model (such as `Gemini Helium (Low)`) for `antigravity-cli`.
- Every experiment records a schema-valid `results.yaml` 3-state observation ledger (`confirmed`, `changed`, `inconclusive`), registers a public `citena.ExperimentWitness` entry in repo-root `sources.yaml`, backfills `source_id` citations into the matching `harnesses/*/*.yaml` leaves, and yields minimal clean-room reproducers suitable for upstream `/feedback` reports.

### Check

- `check-jsonschema --schemafile schemas/experiment-spec.schema.json experiments/rendering/*/spec.yaml`, `check-jsonschema --schemafile <citena-schemas>/ledger.schema.json experiments/rendering/*/results.yaml`, pass-2 `.details` validation against `schemas/experiment-details.schema.json`, `plans -C . check --strict`, and `nix flake check` all exit `0`.
- Every rendering canary emits an explicit 3-state outcome (`confirmed`, `changed`, or `inconclusive`) keyed by `(harness, harness_version)` with UTF-8 normalized byte SHA-256 `artifact_hashes` over scrubbed pane captures and zero leaked host paths or private repository names.
