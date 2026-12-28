---
state: implemented
needs:
  - canonical-tool-taxonomy
  - harness-tool-mappings
---

# Canonical tools

## Observed state

Native tool names such as `Bash`, `Read`, `Skill`, `run_command`, `read_file`, and `invoke_subagent` appear scattered across hook matcher notes and transcript notes in [`docs/research/harnesses/observability-and-transcripts.md`](../../../docs/research/harnesses/observability-and-transcripts.md), with no canonical tool taxonomy or cross-harness argument mapping.

## Non-goals

- Hook interception semantics on tool execution belong to [03 Lifecycle and hooks](../03%20Lifecycle%20and%20hooks/_0-overview.md).
- Permission deny rules and OS sandbox containment belong to [06 Permissions and sandboxing](../06%20Permissions%20and%20sandboxing/_0-overview.md).
- Exhaustive JSON Schema mirrors of every optional tool parameter for every harness are excluded; only canonical matcher and inspection argument slots (command string, file path, search pattern, URL, skill name, MCP server/tool) are tracked.

## Rabbit holes

> [!WARNING]
> Do not assume a 1-to-1 bijection between canonical tool classes and native tools; some harnesses split one canonical class into multiple tools (for example `edit_file` plus `write_file`), combine multiple classes into one tool (for example Codex `apply_patch`), or fold one class into another (for example Antigravity CLI loading skills via `read_file` on `*/SKILL.md`).

- Do not hardcode Claude Code's capitalized tool names (`Bash`, `Read`, `Edit`) as canonical IDs; canonical IDs must stay lowercase and vendor-neutral.

## Subsystem contract

`02 Canonical tools` separates the vendor-neutral tool taxonomy and JSON Schemas from per-harness native tool mappings so lifecycle matchers, permission rules, and transcript parsers target stable canonical classes while vendor names stay isolated in harness leaves.

## Desired state

- `canonical/tools.yaml` defines all 13 portable tool classes (`shell`, `file_read`, `file_write`, `file_edit`, `file_search`, `content_search`, `web_fetch`, `web_search`, `mcp`, `skill`, `subagent`, `user_prompt`, `todo`) and their normalized argument slots.
- `harnesses/{claude-code,antigravity-cli,opencode,codex}/tools.yaml` map every canonical tool class to one or more native tool names, argument key paths, MCP naming conventions, and explicit `null`/synthetic-predicate notes where no dedicated native tool exists.
- Both canonical and harness tool specs validate offline against `schemas/canonical/tools.schema.json` and `schemas/harness/tools.schema.json`.

### Check

- `check-jsonschema --schemafile schemas/canonical/tools.schema.json canonical/tools.yaml` exits `0`.
- `check-jsonschema --schemafile schemas/harness/tools.schema.json harnesses/*/tools.yaml` exits `0`.
- Every tool class defined in `canonical/tools.yaml` has an explicit entry in each harness's `tools.yaml` (mapped, synthetic-predicate, or explicitly `unsupported`).
