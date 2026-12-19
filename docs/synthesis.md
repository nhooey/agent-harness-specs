# Agent Harness Specs — Discussion Synthesis

Declarative, data-only specifications of coding-agent harness lifecycle events, capabilities, and per-harness hook mappings.
This document distills the architectural discussion that motivated `agent-harness-specs` and links to the supporting research reports in [`docs/research/`](research/).

**Historical snapshot:** this synthesis and the reports under [`docs/research/`](research/) capture initial discovery notes; `canonical/` and `harnesses/` are the authoritative specification once populated, and `citena` is a standalone Clojure (JVM) Phase 1 repository (`github:nhooey/citena`) exporting schemas and CLI verification rather than a Rust crate inside `agent-skills-citena`.

## Purpose and evolution

`agent-harness-specs` holds per-harness specifications mapped onto a single canonical lifecycle event tree in declarative YAML (no runtime code).
It is designed to mature across three consumption stages:

1. **Stage 1 (Human reference):** an unstable, version-tracked reference catalog comparing harnesses, proprietary hook names, capabilities, and fidelity gaps.
2. **Stage 2 (LLM inference):** a structured reference (with generated Markdown views) consumed by coding agents when authoring or porting cross-harness plugins and hooks.
3. **Stage 3 (Programmatic consumption):** a JSON Schema 2020-12 validated data source consumed by downstream compilers and adapters (such as `agent-plugin-adapters` and a future `agent-skills-citena` compliance-check compiler) to emit native harness configs and surface capability gaps at build time.

## Why this repository exists

Live research confirmed that no open-source project provides a purely declarative, data-only registry mapping canonical coding-agent lifecycle events to per-harness hooks and capabilities (see [Harness spec registries prior art](research/prior-art/harness-spec-registries.md)).

- **Code-first libraries lock mappings in code:** [`speakeasy-api/agenthooks`](https://github.com/speakeasy-api/agenthooks) (MIT, Go) covers 10 harnesses including Antigravity CLI (`agy`), Claude Code, and OpenCode, and serves as an upstream reference oracle for provider quirks—but its mappings live in Go adapters rather than reusable data.
- **Data-only observability specs are observe-only:** [`open-telemetry/semantic-conventions-genai`](https://github.com/open-telemetry/semantic-conventions-genai) provides the right Weaver-style YAML registry architecture and domain nouns, but has zero pre/post interception semantics.
- **Silent enforcement gaps happen without a capability spec:** assuming a tool or hook (such as `cc-safety-net` or `PreCompact`) exists universally leads to silent gaps on harnesses that lack it.

## Core design principles

### Canonical naming

Use a hierarchical, dot-delimited `<domain>.<boundary>` event tree rather than deferring to any single harness's proprietary names:

- **Domain axis (inspired by OTel GenAI and ACP):**
  - `session`
  - `prompt`
  - `model`
  - `tool`
  - `permission`
  - `compaction`
  - `subagent`
  - `turn`
- **Boundary axis (interception semantics):**
  - `before_*` and `after_*` for synchronous interceptable boundaries (e.g., `tool.before_execute`, `model.before_call`, `compaction.before`).
  - `start`, `end`, and `error` for lifecycle transitions (e.g., `session.start`, `subagent.stop`).
- **Proprietary names live only in per-harness leaves:** each `(canonical_event, harness)` edge records `native_name` (or `null` plus emulation/backfill notes), `config_surface`, `capabilities` (`observe`, `block`, `ask_user`, `mutate_input`, `mutate_output`, `inject_context`), `wire_protocol`, `matcher_support`, and explicit fidelity `gaps`.

### Capability-based target abstraction

Abstract harnesses—and analogously forges, OS sandboxes, and git hook runners—into composable capability traits rather than vendor-specific conditionals:

- **Portable baseline (All 3 initial harnesses: Claude Code, Antigravity CLI, OpenCode):**
  - `pre_tool_use`: universal synchronous block and argument-rewrite gate.
  - `post_tool_use`: universal observe and full-output-replace surface (read-modify-write requires a trait because Antigravity's `overwriteResult` is blind).
  - `session_start`, `turn_entry`, and `turn_end` (observe-only): universal telemetry and state-snapshot baseline.
- **Optional capability traits:**
  - `trait:stop_veto` (Claude Code, Antigravity CLI)
  - `trait:compaction_guard` (Claude Code, OpenCode)
  - `trait:permission_intercept` (Claude Code, OpenCode; lowers to `PreToolUse` in Antigravity CLI)
  - `trait:per_llm_call_transform` (Antigravity CLI, OpenCode)
  - `trait:governance_lifecycle` (Claude Code)
  - `trait:runtime_shaping` (OpenCode)
- **Explicit fallback ladders:** downstream rules target a capability and declare an ordered fallback ladder (e.g., `sandbox.fs_deny_read` → `harness.pre_tool_use.shell` → `skill.prose`), surfacing enforcement gaps at build time.

## Upstream context: compliance compiler and observability

This repository fits into a broader three-part architecture for deterministic and inference-backed compliance:

- **Provenance and check fragments in skill repos (`agent-skills-citena`):**
  - Citation trees justify human-facing READMEs and agent-facing `SKILL.md` files alongside typed programmatic or inference check fragments and skill-suggested default placement fragments.
  - Three-tier declarative YAML merge (`skill default` → `estate override` → `repo override`) lets checks move freely across stages (sandbox, harness hooks, git hooks, build checks, forge events, periodic sweeps) based on cost and hit-rate.
- **Real engines over hand-rolled parsers:**
  - Use `brush-parser` (Rust) for shell AST parsing, macOS Seatbelt (`sandbox-exec`) for kernel-level TCC containment, native git `pre-push` stdin for push guards, `ast-grep` for structural taste lints, `gitleaks` for staged secret scanning, and `OSC 9;4` / `cmux` for live progress reporting.
- **Skill design and attribution observability:**
  - Prefer focused, self-contained, autocomplete-friendly skills over 2-hop umbrella TOC routers.
  - Track skill exposure and influence in toggleable cost tiers (`off`, `passive`, `active`, `post-hoc`) stored in an adjacent local SQLite database rather than polluting outputs.
  - Close post-hoc transcript blind spots (especially Antigravity CLI's omitted `<skills>` catalog and `<user_rules>` block, and symlink realpaths/SHA-256 hashes across all harnesses) with a minimal `SessionStart` snapshot hook.

## Research index

- **Prior art:**
  - [Harness spec registries and cross-harness hook prior art](research/prior-art/harness-spec-registries.md)
  - [Compliance, sandboxing, parsing, and telemetry tools prior art](research/prior-art/compliance-and-enforcement-tools.md)
  - [`agent-skills-citena` design alignment](research/prior-art/citena-alignment.md)
- **Harness verification:**
  - [Cross-harness lifecycle events and hook mapping](research/harnesses/lifecycle-events-and-hooks.md)
  - [Live and post-hoc observability, transcripts, and compaction](research/harnesses/observability-and-transcripts.md)
