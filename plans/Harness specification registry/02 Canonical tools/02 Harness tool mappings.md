---
state: implemented
observed-commit: fd64a19
needs:
  - canonical-tool-taxonomy
  - citations-and-experiment-ledger
touches:
  - harnesses/claude-code/tools.yaml
  - harnesses/antigravity-cli/tools.yaml
  - harnesses/opencode/tools.yaml
  - harnesses/codex/tools.yaml
---

# Harness tool mappings

## Observed state

Tool names for Claude Code (`Bash`, `Read`, `Skill`), Antigravity CLI (`run_command`, `read_file`, `invoke_subagent`), and OpenCode (`skill`, `read`) are mentioned informally in [`docs/research/harnesses/observability-and-transcripts.md`](../../../docs/research/harnesses/observability-and-transcripts.md), with no verified mapping for OpenAI Codex or complete cross-harness tool catalog.

## Desired state

- `harnesses/claude-code/tools.yaml` maps every canonical tool class to Claude Code's verified native tool names (`Bash`, `Read`, `Write`, `Edit`, `Glob`, `Grep`, `WebFetch`, `WebSearch`, `Skill`, `Agent`, `AskUserQuestion`, `Task*`/`Todo*`), argument field names, and `mcp__<server>__<tool>` naming convention.
- `harnesses/antigravity-cli/tools.yaml` maps every canonical tool class to Antigravity CLI's verified native tool names (`run_command`, `read_file`, `write_file`, `edit_file`, `invoke_subagent`, `define_subagent`, `manage_subagents`, `send_message`, `list_resources`, `read_resource`, `manage_task`, `schedule`, `swarm`, `ask_question`, `update_steps`, `search_web`), exact camelCase/PascalCase argument keys (`CommandLine`, `Path`, `BypassSandbox`), `mcp_<server>_<tool>` naming convention, and synthetic `tool.skill` detection (`read_file` on `*/SKILL.md`).
- `harnesses/opencode/tools.yaml` maps every canonical tool class to OpenCode's verified native tool names (`bash`, `read`, `write`, `edit`, `glob`, `grep`, `webfetch`, `websearch`, `skill`, `task`, `todowrite`), argument keys, and MCP tool naming pattern, marking any unverified tool signature with `verification_status: unverified`.
- `harnesses/codex/tools.yaml` maps every canonical tool class to OpenAI Codex's verified native tool names (including shell execution, `apply_patch` covering both `tool.file_write` and `tool.file_edit`, web search, MCP naming, and orchestration tools), argument keys, and `stability`/`feature_flag` qualifiers, marking unverified tool signatures with `verification_status: unverified`.
- Every `verified` or `partial` mapping entry carries claim-level `citations[]` pointing to repo-root `sources.yaml` (`git_span`, `web_doc`, or `local_cli` — zero dangling `experiments/` references); `unsupported` entries permit optional citations (recommended when explicit negative evidence exists); `unverified` entries carry zero citations.

## Transition

- Inspect official documentation and local installed harness binaries (`claude`, `agy`, `opencode`, `codex`) to verify exact native tool names, argument keys, and MCP naming conventions.
- Author `harnesses/{claude-code,antigravity-cli,opencode,codex}/tools.yaml` with repo-root `sources.yaml` citations (`git_span`, `web_doc`, `local_cli`).
- Validate all four files offline against `schemas/harness/tools.schema.json` using `check-jsonschema`, `yamllint`, and `scripts/validate-registry.sh`.
