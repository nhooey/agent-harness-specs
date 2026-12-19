---
state: approved
observed-commit: fd64a19
needs:
  - registry-layout-and-envelope
touches:
  - canonical/tools.yaml
  - schemas/canonical/tools.schema.json
  - schemas/harness/tools.schema.json
---

# Canonical tool taxonomy

## Observed state

No canonical tool taxonomy or tool-mapping JSON Schema exists in the repository.

## Desired state

- `canonical/tools.yaml` defines all 13 vendor-neutral tool classes grouped by side-effect profile (`read_only`, `workspace_mutate`, `exec`, `network`, `orchestration`, `meta`):
  - `tool.shell`: command execution in a shell or PTY (`command`, `cwd`, `timeout`).
  - `tool.file_read`: reading file contents (`path`, `start_line`, `end_line`).
  - `tool.file_write`: creating or overwriting files (`path`, `content`).
  - `tool.file_edit`: targeted in-place file edits (`path`, `old_text`, `new_text`).
  - `tool.file_search`: path/glob discovery (`pattern`, `root`).
  - `tool.content_search`: text/regex search across files (`pattern`, `root`, `glob`).
  - `tool.web_fetch` and `tool.web_search`: outbound HTTP fetch and web search (`url`, `query`).
  - `tool.mcp`: dynamic Model Context Protocol tool invocation (`server`, `tool_name`, `pattern_template`).
  - `tool.skill`: explicit skill loading (`skill_name`, `skill_path`).
  - `tool.subagent`: spawning or messaging a child agent (`role`, `agent_type`, `prompt`).
  - `tool.user_prompt` and `tool.todo`: interactive user questions and task/checklist updates.
- `schemas/canonical/tools.schema.json` and `schemas/harness/tools.schema.json` validate the taxonomy and per-harness tool mappings offline with `additionalProperties: false`, supporting one-to-many and many-to-one native tools (such as Codex `apply_patch` covering both `tool.file_write` and `tool.file_edit`), argument path remapping, MCP naming patterns, synthetic detection predicates (such as `read_file` matching `*/SKILL.md`), optional `stability`/`deprecated_in`/`feature_flag`, and `verification_status` ↔ `citations[]` cardinality (`verified`/`partial` require `minItems: 1`, `unsupported` permits optional citations, `unverified` forbids citations; citation objects are validated in pass 2 against `citena`'s exported `citations.schema.json`).

## Transition

- Create `schemas/canonical/tools.schema.json` and `schemas/harness/tools.schema.json` referencing `../common.schema.json`.
- Author `canonical/tools.yaml` with all 13 canonical tool classes, side-effect profiles, and normalized argument slots.
- Validate `canonical/tools.yaml` offline with `check-jsonschema` and `yamllint`.
