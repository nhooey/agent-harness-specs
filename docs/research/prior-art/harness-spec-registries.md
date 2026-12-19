# Prior Art: Declarative Cross-Harness Lifecycle and Hook Mapping Registries

No existing open-source project provides a purely declarative, data-only (no-code) registry mapping canonical coding-agent lifecycle events to per-harness proprietary hook names, capabilities (`block`, `mutate`, `inject`, `observe`), and fidelity gaps.
Existing prior art splits into code-first cross-harness hook libraries/syncers, data-only observability specs, and editor-to-agent wire protocols.

## Candidate comparison

| Candidate | Status & License | Data-only tree | Per-harness capability matrix | Harness coverage | 3-stage fitness (Human / LLM / Codegen) | Farm-out verdict |
| --- | --- | --- | --- | --- | --- | --- |
| [`speakeasy-api/agenthooks`](https://github.com/speakeasy-api/agenthooks) | Active (Go); MIT | No (Go types & `provider/` adapters) | Strong in code (decisions, quirks, `Backfilled` gaps) | **10 harnesses:** Claude Code, Cursor, Codex, Gemini CLI, OpenCode, **Antigravity CLI (`agy`)**, Copilot CLI, Copilot VS Code, Kimi Code, OpenClaw | Med / Low–Med / High *(Go runtime only)* | **Partial adopt:** best upstream oracle for provider quirks; not a data-only spec |
| [`dyoshikawa/rulesync`](https://github.com/dyoshikawa/rulesync) | Active (TS CLI); MIT | Partial (`.rulesync/hooks.json` input; TS adapters) | Partial (warns on unsupported; no mutate/inject matrix) | Broad (rules); partial (hooks; no Antigravity CLI verified) | Low / Med / Med *(CLI compiler, not registry)* | **Partial adopt (schema inspiration):** borrow input shape if useful, not registry |
| [`weykon/agent-hooks`](https://github.com/weykon/agent-hooks) | Active (Rust crate); MIT | No (Rust `ToolAdapter` trait + JSONL bridge) | Partial (observe/register focus) | 7 harnesses (no Antigravity CLI) | Low / Low / Low | **Do not adopt:** narrower than `speakeasy-api/agenthooks` |
| [`runkids/ai-hooks-integration`](https://github.com/runkids/ai-hooks-integration) | Active (Skill + Python); license unverified | Partial (Markdown tables + Python scripts) | Partial (examples; no formal schema) | 4 harnesses (no Antigravity CLI or Codex) | High / High / Low | **Pattern only:** proves `SKILL.md` wrapper for Stage 1–2, unusable for Stage 3 |
| [`open-telemetry/semantic-conventions-genai`](https://github.com/open-telemetry/semantic-conventions-genai) | Active CNCF (`Development`); Apache-2.0 | **Yes** (Weaver YAML registry) | None (observe-only telemetry; zero hooks) | Harness-agnostic | High / Med / High *(Weaver codegen)* | **Partial adopt:** borrow Weaver YAML→docs/schema pattern and domain nouns |
| [`agentclientprotocol/agent-client-protocol`](https://github.com/agentclientprotocol/agent-client-protocol) | Active (Zed / JetBrains); Apache-2.0 | Yes (JSON Schema from Rust) | None for hooks (IDE↔agent JSON-RPC) | Protocol-level | High / Med / High *(for RPC clients)* | **Partial adopt:** session/turn vocabulary only; wrong layer for hooks |
| [`SchemaStore`](https://github.com/SchemaStore/schemastore) ([`claude-code-settings.json`](https://json.schemastore.org/claude-code-settings.json)) | Active; Apache-2.0 | Yes (per-tool JSON Schema) | Single harness only | Claude Code only | Low / Med / High *(output validation)* | **Adopt at Stage 3:** offline validator for emitted Claude Code configs |

### Evaluated and ruled out

- **[`intellectronica/ruler`](https://github.com/intellectronica/ruler):** rule, instruction, and MCP syncer only; no runtime hook or lifecycle event mapping.
- **[`agentskills.io`](https://agentskills.io):** portable `SKILL.md` packaging standard, not lifecycle hooks.
- **[`modelcontextprotocol.io`](https://modelcontextprotocol.io) (MCP):** client-server tool/resource/elicitation protocol; explicitly leaves pre/post interception hooks to host runtimes.
- **[`AI-Engineer-Foundation/agent-protocol`](https://github.com/AI-Engineer-Foundation/agent-protocol):** RESTful task/step/artifact API; no internal lifecycle hooks or harness mapping.
- **Single-harness tools:** `hookify`, `GowayLee/cchooks`, `opencode-yaml-hooks`, and `opencode-hooks-plugin` are single-harness implementation references rather than cross-harness registries.

## Deep-dive on the top four candidates

### 1. `speakeasy-api/agenthooks`

- **Scope:** write-once, run-everywhere Go library for coding-agent lifecycle hooks across 10 harnesses, explicitly including Antigravity CLI (`agy`), Claude Code, and OpenCode.
- **Strengths:** models canonical lifecycle events (`OnToolPre`, `OnToolPost`, `OnPrompt`, `OnSessionStart`, `OnStop`, `OnAny`), canonical tool classes (`ToolShell`, MCP), normalized decisions (`Allow`, `Deny`, `AskUser`, `NoDecision`), fallback policies (`FailClosed`, `FallbackDeny`, `Policy.Unsupported`), unknown-field preservation, and synthesized `Backfilled: true` events.
- **Gaps:** all mappings and quirk matrices live in Go code (`provider/`), not a standalone YAML/JSON specification suitable for LLM inference or multi-language config generation.

### 2. `dyoshikawa/rulesync`

- **Scope:** unified TypeScript CLI syncing rules, commands, MCP, subagents, skills, and hooks from `.rulesync/` into native per-agent config files.
- **Strengths:** versioned declarative `.rulesync/hooks.json` input shape (`sessionStart`, `preToolUse`, `postToolUse`) with native config emission.
- **Gaps:** translation tables live in imperative TypeScript adapters, lack explicit mutation/injection/wire-protocol capability modeling, and lack verified Antigravity CLI hook support.

### 3. `open-telemetry/semantic-conventions-genai`

- **Scope:** CNCF normative Weaver YAML registry (`model/gen-ai/`) defining GenAI agent, tool, and session telemetry.
- **Strengths:** gold-standard data-only YAML registry validated by schema and compiled into both human/LLM Markdown docs and typed code.
- **Gaps:** strictly observe-only (`Development` stability) with zero concept of synchronous pre-execution interception (`block`, `ask`, `mutate_input`, `inject_context`) or harness config paths.

### 4. `runkids/ai-hooks-integration`

- **Scope:** reusable `SKILL.md` with Markdown reference tables and Python installers for Claude Code, Gemini CLI, Cursor, and OpenCode.
- **Strengths:** validates packaging a thin `SKILL.md` around reference material for Stage 1–2 consumption.
- **Gaps:** prose Markdown tables cannot drive Stage 3 validation or codegen, and coverage omits Antigravity CLI and Codex CLI.

## Adoption and naming recommendation

- **Build a thin YAML + JSON Schema 2020-12 registry** separating the canonical event tree (`events/*.yaml`) from per-harness mappings (`harnesses/*.yaml`), generating Markdown views from YAML rather than hand-maintaining prose tables.
- **Partially adopt prior art:**
  - Track `speakeasy-api/agenthooks` `provider/` adapters as an upstream reference oracle for harness quirks.
  - Borrow OpenTelemetry Weaver's YAML→docs/schema architecture and domain noun vocabulary.
  - Use SchemaStore schemas offline to validate Stage 3 emitted configs.
- **Use hierarchical dot-delimited canonical names (`<domain>.<boundary>`):**
  - Domains: `session`, `prompt`, `model`, `tool`, `permission`, `compaction`, `subagent`, `turn`.
  - Boundaries: `before_*` / `after_*` for synchronous interceptable hooks; `start` / `end` / `error` for lifecycle transitions.
  - Keep proprietary names (`PreToolUse`, `tool.execute.before`, `BeforeTool`) strictly in per-harness mapping leaves.
