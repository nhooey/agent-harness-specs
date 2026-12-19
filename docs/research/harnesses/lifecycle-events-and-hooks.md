# Cross-Harness Lifecycle Events and Hook Mapping

Verified mapping of workflow lifecycle events and corresponding hooks/plugin events across **Claude Code (CC)**, **Antigravity CLI (Agy)**, and **OpenCode**.

## Primary sources

- **Claude Code:** [Official Hooks Reference](https://code.claude.com/docs/en/hooks)
- **Antigravity CLI:** [Antigravity Hooks Reference](https://antigravity.google/docs/hooks.md) (cross-checked with local builtin `agy-customizations/docs/hooks.md`)
- **OpenCode:** [Official Plugins Docs](https://opencode.ai/docs/plugins), [`packages/plugin/src/index.ts`](https://github.com/anomalyco/opencode/blob/dev/packages/plugin/src/index.ts), and V2 [`packages/plugin/src/README.md`](https://raw.githubusercontent.com/anomalyco/opencode/dev/packages/plugin/src/README.md)

## 1. Common lifecycle events (All 3: CC + Agy + OpenCode)

Ordered by workflow lifecycle phase.

| Lifecycle phase | Workflow moment | Claude Code (CC) | Antigravity CLI (Agy) | OpenCode |
| --- | --- | --- | --- | --- |
| **Session & environment** | Session begins | `SessionStart` (inject, observe) | `SessionStart` (inject `injectSteps`, observe) | `event` `session.created` (observe; plugin init runs at load) |
| **Turn / invocation** | User prompt / turn entry | `UserPromptSubmit` (block, inject, observe) | `PreInvocation` at `invocationNum == 0` (terminate, inject, observe) | `chat.message` / `ctx.session.hook("prompt")` (mutate, observe) |
| **Tool execution** | Before tool execution | `PreToolUse` (allow/deny/ask/defer, mutate `updatedInput`, inject, observe) | `PreToolUse` (allow/deny/ask/force_ask, `permissionOverrides`, shallow `overwrite`, observe) | `tool.execute.before` / `ctx.tool.hook("execute.before")` (block via `throw`, mutate args, observe) |
| **Tool execution** | After tool execution | `PostToolUse` (mutate `updatedToolOutput`, inject, observe; success only) | `PostToolUse` (blind `overwriteResult`, observe; also fires on failure with `error`) | `tool.execute.after` / `ctx.tool.hook("execute.after")` (mutate output, observe) |
| **Termination** | Turn ends / agent idle | `Stop` (sync stop-veto via exit `2` or `decision: "block"`, observe) | `Stop` (sync stop-veto via `decision: "continue"`, observe) | `event` `session.idle` / `ctx.session.hook("experimental.idle")` (observe; async) |
| **Termination** | Turn / session error | `StopFailure` (observe; matches error type) | `Stop` with `terminationReason: "ERROR"` (continue, observe) | `event` `session.error` (observe) |

**Execution-model differences across all hooks:**

- **Claude Code:** configured in `settings.json`; supports five handler types (`command`, `http`, `mcp_tool`, `prompt`, `agent`); JSON on `stdin`/`stdout` plus exit code `2` blocking.
- **Antigravity CLI:** configured in `hooks.json`; synchronous `type: "command"` only; strict camelCase protojson; user/workspace hooks fail open while org/sandbox/SDK hooks fail closed.
- **OpenCode:** in-process JS/TS plugins (`@opencode/plugin` Promise or Effect API); interception hooks mutate `output` in place (or `throw` to abort), while `event` bus subscribers are observe-only.

## 2. Subset-shared lifecycle events (2-of-3 clusters)

### Cluster A: Claude Code + OpenCode *(absent in Antigravity CLI)*

| Lifecycle phase | Workflow moment | Claude Code (CC) | OpenCode |
| --- | --- | --- | --- |
| **Session & environment** | Disk file changes | `FileChanged` (observe; filename/glob matcher) | `event` `file.edited` / `file.watcher.updated` (observe) |
| **Turn / invocation** | Slash-command interception | `UserPromptExpansion` (block, inject, observe) | `command.execute.before` (mutate, inject) + `event` `command.executed` |
| **Tool execution** | Dedicated permission prompt | `PermissionRequest` (allow/deny, mutate `updatedInput`, observe) | `permission.ask` (`allow`/`deny`/`ask`) + `event` `permission.asked` / `permission.updated` |
| **Compaction** | Pre-compaction | `PreCompact` (`manual` / `auto`; observe, inject) | `experimental.session.compacting` / `ctx.session.hook("compaction")` (inject, override prompt) |
| **Compaction** | Post-compaction | `PostCompact` (observe, inject) | `event` `session.compacted` / `ctx.session.hook("compaction")` result (observe) |
| **Subagents / tasks** | Task / todo updates | `TaskCreated` (block, observe); `TaskCompleted` (observe; blocking `Unverified`) | `event` `todo.updated` (observe) |
| **Termination** | Session end / delete | `SessionEnd` (observe; matches exit reason) | `event` `session.deleted` (observe) |

Antigravity folds permission prompts into `PreToolUse` (`ask` / `force_ask`) and has no compaction, file-watcher, slash-command, task, or session-end hooks.

### Cluster B: Claude Code + Antigravity CLI *(absent in OpenCode)*

| Lifecycle phase | Workflow moment | Claude Code (CC) | Antigravity CLI (Agy) |
| --- | --- | --- | --- |
| **Tool execution** | Post-tool-round boundary | `PostToolBatch` (after a full parallel batch resolves) | `PostInvocation` (inject `injectSteps`, `terminationBehavior`: `force_continue` / `terminate`, observe) |
| **Termination** | Synchronous stop-veto | `Stop` (exit `2` or `decision: "block"`) | `Stop` (`decision: "continue"` + `reason`) |

### Cluster C: Antigravity CLI + OpenCode *(absent in Claude Code)*

| Lifecycle phase | Workflow moment | Antigravity CLI (Agy) | OpenCode |
| --- | --- | --- | --- |
| **Turn / invocation** | Per-LLM-call hook inside multi-tool loops | `PreInvocation` (`invocationNum: 0, 1, 2, ...`; terminate, inject, observe) | `experimental.chat.system.transform`, `experimental.chat.messages.transform`, `chat.params`, `chat.headers`, `ctx.session.hook("model.request")` |

Claude Code's `UserPromptSubmit` fires per user prompt rather than before every follow-up model call after tool results.

## 3. Single-harness exclusives (1-of-3)

### Claude Code only

- **Session & environment:**
  - `Setup` (`init` / `maintenance` bootstrap)
  - `ConfigChange` (mid-session settings/skills reload observer)
  - `CwdChanged` and `DirectoryAdded`
  - `WorktreeCreate` / `WorktreeRemove`
- **Context & rules:**
  - `InstructionsLoaded` (`CLAUDE.md` and `.claude/rules/*.md` at startup, lazy load, and post-compaction)
- **Turn / invocation:**
  - `PreModelSwitch` (gates model switching)
  - `PostModelSwitch` (`Unverified` on primary docs; secondary mirror only)
  - `Interrupt` and `MessageDisplay`
- **Tool execution & permissions:**
  - `PostToolUseFailure`
  - `PermissionDenied` (supports `hookSpecificOutput.retry: true`)
  - `PreSkillShellCommand` (gates inline `!` commands inside skills)
  - `Elicitation` / `ElicitationResult` (MCP user-input interception)
- **Subagents & notifications:**
  - `SubagentStart` / `SubagentStop`
  - `TeammateIdle`
  - `Notification`
- **Non-shell handler types:** `http`, `mcp_tool`, `prompt`, and `agent` handlers.

### Antigravity CLI only

- **Turn / invocation:**
  - `PostInvocation` loop-control verbs (`terminationBehavior: "force_continue" | "terminate"`)
  - Typed `injectSteps` (`systemMessage` with hidden `metadata.user_markdown`, `userMessage`, `errorMessage`)
- **Tool execution:**
  - `PreToolUse` `"force_ask"` (bypasses "Always Allow" cache) and temporary `permissionOverrides`
  - `PostToolUse` blind `overwriteResult` (replaces result without receiving original output)
- **Termination:**
  - Rich `Stop` telemetry (`terminationReason` enum, `fullyIdle`, `continuationActive` loop guard)

### OpenCode only

- **Session & environment:**
  - `shell.env` (mutates environment variables before PTY execution)
  - `config` / `auth` plugin hooks (exact signatures `Unverified`)
  - Infrastructure observers (`server.connected`, `lsp.updated`, `installation.updated`, `session.status`, `session.diff`)
  - V2 session hooks (`fork`, `context`, `generate`, `title`, `http.request`, `http.response`, `experimental.ws.*`, `retry`, `experimental.step`)
- **Tool surface:**
  - `tool.definition` (rewrites tool descriptions and JSON schemas before model exposure)
  - `tool` and domain transforms (`agent`, `command`, `integration`, `mcp`, `model`, `provider`, `reference`, `skill`, `tool`, `vcs`, `websearch`)
- **Turn / invocation:**
  - `chat.params` / `chat.headers`
  - `experimental.chat.system.transform` / `experimental.chat.messages.transform`
  - `experimental.text.complete`
- **Streaming & TUI observers:** `message.updated`, `message.removed`, `message.part.updated`, and `tui.*` events.

## 4. Capability-hierarchy summary

- **Portable baseline (All 3 harnesses):**
  - `pre_tool_use`: universal synchronous block and argument-rewrite gate.
  - `post_tool_use`: universal observe and full-output-replace surface.
  - `session_start`, `turn_entry`, and `turn_end` (observe-only): universal telemetry and state-snapshot baseline.
- **Optional capability traits:**
  - `trait:stop_veto` (CC + Agy)
  - `trait:compaction_guard` (CC + OpenCode)
  - `trait:permission_intercept` (CC + OpenCode; lowers to `PreToolUse` in Agy)
  - `trait:per_llm_call_transform` (Agy + OpenCode; degrades to per-turn `UserPromptSubmit` in CC)
  - `trait:governance_lifecycle` (CC only)
  - `trait:runtime_shaping` (OpenCode only)
