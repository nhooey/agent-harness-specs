---
state: implemented
observed-commit: fd64a19
needs:
  - cross-domain-schema-validation
touches:
  - README.md
  - AGENTS.md
  - CLAUDE.md
---

# Human and agent reference docs

## Observed state

The repository root on `master` (`fd64a19`) contains the initial Plan `15` root skeleton (`README.md`, `AGENTS.md`, `CLAUDE.md` symlink, MIT `LICENSE`) alongside [`docs/synthesis.md`](../../../docs/synthesis.md) and [`docs/research/`](../../../docs/research/).
`README.md` and `AGENTS.md` describe only the empty directory layout and do not yet document the populated canonical/harness registry, capability-trait rollup, task-to-file agent routing table, or `nix flake check` validation workflow.

## Desired state

- `README.md` provides a concise Stage 1 human overview:
  - Repository purpose, three-stage consumption roadmap (human reference, LLM inference, programmatic validation/codegen), and sibling repository boundaries.
  - Directory layout map (`canonical/`, `harnesses/<harness>/`, `schemas/`, `scripts/`, `test/`, `sources.yaml`, `watch.yaml`, `experiments/`, `docs/`, `plans/`).
  - Compact cross-harness capability-trait summary table across `claude-code`, `antigravity-cli`, `opencode`, and `codex` (pointing directly to `harnesses/<harness>/*.yaml` for full detail rather than hand-duplicating every hook or path).
  - Overview of the four public citation witness kinds used here (`git_span`, `web_doc`, `local_cli`, `experiment` from `citena`'s six-variant witness union, excluding private `local_file` paths) and how `experiments/` ledgers link specs to [Live harness experiments](../../Live%20harness%20experiments/_0-overview.md).
  - Copy-pasteable offline validation commands (`nix flake check`, `nix build --no-link .#schemas`, `nix develop -c validate`, `nix develop -c tests`, and `nix develop -c plans-check`).
- `AGENTS.md` follows `writing-for-agents` context-pointer discipline for Stage 2 LLM consumers:
  - Explicit task-to-file routing table (which exact canonical + harness YAML files to open when authoring hooks, packaging plugins, configuring discovery/skills, compiling compliance checks, or inspecting observability/transcripts).
  - Hard authoring invariants (strict YAML 1.2 Core Schema enforced by `yamllint` and `yq` with zero anchors/aliases/merge keys/duplicate keys, authoritative Malli schemas in `schemas/*.clj` exporting offline Draft 2020-12 JSON Schemas with zero remote `$id`, claim-level `citations[]` required on `verified`/`partial`, optional on `unsupported`, and forbidden on `unverified`, repo-root `sources.yaml` + `watch.yaml`, strictly structural anchoring with zero `line_range` anchors, `verified_local_version`/`verified_docs_version` provenance, and zero runtime adapter code in the registry).
- `CLAUDE.md` remains a symlink pointing to `AGENTS.md` keeping Claude Code and agent instructions in one source of truth.

## Transition

- Expand `README.md` following `writing-hygiene` and `markdown-hygiene` (one sentence per line, timeless snapshot phrasing, clickable relative links).
- Expand `AGENTS.md` applying `writing-for-agents` context-pointer rules, and confirm `CLAUDE.md` remains a symlink to `AGENTS.md`.
- Run `rumdl` and `markdown-sentence-per-line` across `README.md`, `AGENTS.md`, `docs/**/*.md`, and `plans/**/*.md` (via `nix flake check`), and verify all relative links resolve.
