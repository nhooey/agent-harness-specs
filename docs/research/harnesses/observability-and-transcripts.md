# Live and Post-Hoc Observability, Transcripts, and Compaction

Verified audit of live observation surfaces (hooks, plugins, OTel/telemetry) and post-hoc on-disk persistence (transcripts, SQLite databases, compaction survival) across **Claude Code**, **Antigravity CLI (`agy`)**, and **OpenCode**.

## 1. Verified versions (as of 2026-12-15)

| Harness | Verified local version | Latest upstream version | Notes |
| --- | --- | --- | --- |
| **Claude Code** | `2.1.339` | `2.1.347` ([CHANGELOG.md](https://raw.githubusercontent.com/anthropics/claude-code/main/CHANGELOG.md)) | All cited hook and OTel features (`v2.1.214`–`v2.1.335`) are present in `2.1.339` |
| **Antigravity CLI (`agy`)** | `1.5.26` | `v1.5.30` (2026-12-12, [changelog.md](https://antigravity.google/docs/changelog.md)) | `rootConversationId` (`v1.5.22+`) is in `1.5.26`; `1.5.30` normalized skill paths to `file://` URIs |
| **OpenCode** | `v2.4.6` | `v2.5.1` (2026-12-09, [release v2.5.1](https://github.com/anomalyco/opencode/releases/tag/v2.5.1)) | Both use the V2 SQLite schema (`session_v2`) and `@opencode/plugin` V2 API |

## 2. Live observation surfaces

| Capability | Claude Code ([hooks.md](https://code.claude.com/docs/en/hooks.md), [monitoring-usage.md](https://code.claude.com/docs/en/monitoring-usage.md)) | Antigravity CLI ([hooks.md](https://antigravity.google/docs/hooks.md), [cli/reference.md](https://antigravity.google/docs/cli/reference.md)) | OpenCode V2 ([plugin README](https://raw.githubusercontent.com/anomalyco/opencode/dev/packages/plugin/src/README.md), [session.ts](https://raw.githubusercontent.com/anomalyco/opencode/dev/packages/plugin/src/promise/session.ts)) |
| --- | --- | --- | --- |
| **Rule-load observation** | Dedicated `InstructionsLoaded` (`file_path`, `memory_type`, `load_reason` incl. `compact`) | None | `ctx.session.hook("context")` exposes `metadata.experimental.instructions` (`{ key, text }`) |
| **Skill-load observation** | `PreToolUse`/`PostToolUse` on `Skill`, `PreSkillShellCommand`, and OTel `claude_code.skill_activated` | `PreToolUse`/`PostToolUse` matched on `read_file` for `*/SKILL.md` | `ctx.skill.list()` for catalog + `ctx.tool.hook("execute.before" \| "execute.after")` |
| **Compaction observation** | Dedicated `PreCompact` + `PostCompact` + `SessionStart` (`source: "compact"`) + OTel `claude_code.compaction` | None (must detect `CHECKPOINT` delta via `PreInvocation`) | Dedicated `ctx.session.hook("compaction")` (`SessionContext` + `result: { summary, native, metadata, tokens }`) |
| **Subagent linkage** | `SubagentStart` / `SubagentStop` (`agent_id`, `agent_transcript_path`) | `rootConversationId` (`v1.5.22+`) in hook payloads + `invoke_subagent` tool calls | `ctx.session.hook("experimental.idle")` (`event.background`) + `session_v2.parent_id` |
| **Native OTel export** | Full OTLP metrics/logs/beta traces (`CLAUDE_CODE_ENABLE_TELEMETRY=1`, `OTEL_LOG_TOOL_DETAILS=1`) | None documented (account-level toggle only; `--log-file` for CLI logs) | `Unverified` in `v2.5.1` (built-in [event-logger.ts](https://raw.githubusercontent.com/anomalyco/opencode/dev/packages/core/src/event-logger.ts) logs only 5 internal bus events) |

## 3. Post-hoc transcript and database persistence

Storage locations:

- **Claude Code:** `~/.claude/projects/<encoded-cwd>/<session-id>.jsonl` (subagents in `<session-id>/subagents/agent-<agent_id>.jsonl`).
- **Antigravity CLI:** `~/.gemini/antigravity-cli/brain/<conversation-id>/.system_generated/logs/transcript.jsonl` (compact, truncated) and `transcript_full.jsonl` (untruncated); internal SQLite DB schema is `Unverified`.
- **OpenCode:** `$XDG_DATA_HOME/opencode/opencode.db` (SQLite containing V2 tables `session_v2`, `session_message`, `session_part`, `instruction_blob`, `instruction_state` and legacy V1 tables `session`, `message`, `part`).

| Dimension | Claude Code (`.jsonl`) | Antigravity CLI (`transcript_full.jsonl`) | OpenCode (`opencode.db`) |
| --- | --- | --- | --- |
| **Skill catalog persisted?** | Yes (`attachment.type: "skill_listing"` with `names[]` and 16-hex `digests[]`; no paths) | **No** (`<skills>` system prompt never logged) | V2: `instruction_state` → `instruction_blob` `core/skill-guidance` (SHA-256; no paths); V1: No |
| **Rules / `AGENTS.md` persisted?** | Yes (`attachment.type: "instructions"` with literal content and paths) | **No** (`<user_rules>` never logged) | V2: `instruction_blob` `core/instructions` (literal content, path, SHA-256); V1: No |
| **Skill-load event** | Dedicated `Skill` `tool_use` + `isMeta: true` user message, or `Read` | None (inferred from `read_file` of `*/SKILL.md` or `<SKILL>` block in `USER_INPUT`) | Dedicated `tool: "skill"` part, or `tool: "read"` |
| **Literal `SKILL.md` body stored?** | Yes | Yes in `transcript_full.jsonl` (often truncated in `transcript.jsonl`) | Yes (`state.output`) |
| **Symlink realpath / Nix store path** | Plugins: resolved `/nix/store/`; `~/.claude/skills`: symlink path | Exact path from `<skills>` (includes `/nix/store/` when store-backed) | Discovery directory/symlink only (not resolved to `/nix/store/`) |
| **Content hashes on loaded skills** | None on loaded body (16-hex digests on catalog only) | None | None on loaded body (SHA-256 on V2 catalog/rules only) |
| **Compaction marker** | `system`/`compact_boundary` (`preservedMessages`) + `isCompactSummary: true` | `SYSTEM`/`CHECKPOINT` step (full Markdown summary prose) | V1: `part.type: "compaction"` (`tail_start_id`); V2: `session_message` `type: "compaction"` |
| **Loaded skills post-compaction** | Explicitly re-injected (`attachment.type: "invoked_skills"`) | Evicted from active context (only `CHECKPOINT` summary prose survives unless re-read) | Evicted unless inside `tail_start_id` window or re-invoked |

Shared by all three: transcripts are append-only on disk, so historical verbatim skill loads remain readable after compaction, allowing an offline indexer to compute its own SHA-256 over recorded literal text.

## 4. Minimal live capture matrix (closing post-hoc gaps)

- **Claude Code:**
  - `SessionStart` (`startup|resume|compact|fork`): snapshot resolved `realpath` and SHA-256 of discovered skill directories.
  - `InstructionsLoaded`: log `file_path`, `realpath`, SHA-256, `memory_type`, and `load_reason`.
  - `PreCompact` + `PostCompact`: log `trigger`, `custom_instructions`, and `compact_summary`.
  - Optional OTel (`OTEL_LOGS_EXPORTER` + `OTEL_LOG_TOOL_DETAILS=1`): captures `claude_code.skill_activated` and `claude_code.compaction` without shell-hook overhead.
- **Antigravity CLI (`agy`):**
  - `SessionStart` *(mandatory)*: snapshot `conversationId`, `rootConversationId`, `workspacePaths`, and resolved `realpath` + SHA-256 of active rules (`GEMINI.md`, `AGENTS.md`, `.agents/rules/*`, `~/.gemini/config/`) and discovered `SKILL.md` files—because none of `<skills>` or `<user_rules>` is written to `transcript*.jsonl`.
  - `PreToolUse` (matcher `read_file`): log `realpath` and SHA-256 when `Path` matches `*/SKILL.md` or rule files.
  - `PreInvocation`: watch `transcriptPath` for new `CHECKPOINT` steps if live compaction detection is required.
- **OpenCode V2:**
  - Plugin `setup()` + `ctx.skill.list()`: snapshot resolved skill catalog with `realpath` and SHA-256 at startup.
  - `ctx.session.hook("context")` (debounced): record `metadata.experimental.instructions` (`{ key, text }`).
  - `ctx.session.hook("compaction")`: record compaction trigger, summary, and metadata.
  - `ctx.tool.hook("execute.after")` (filtered to skill/read tools): record loaded skill `realpath` and SHA-256.
