---
state: implemented
observed-commit: fd64a19
needs:
  - canonical-enforcement-and-sandboxing
  - citations-and-experiment-ledger
touches:
  - harnesses/claude-code/permissions-sandbox.yaml
  - harnesses/antigravity-cli/permissions-sandbox.yaml
  - harnesses/opencode/permissions-sandbox.yaml
  - harnesses/codex/permissions-sandbox.yaml
---

# Harness enforcement mappings

## Observed state

Enforcement and sandbox facts for Claude Code, Antigravity CLI, and OpenCode live as prose notes across [`docs/research/prior-art/compliance-and-enforcement-tools.md`](../../../docs/research/prior-art/compliance-and-enforcement-tools.md) and [`docs/research/harnesses/lifecycle-events-and-hooks.md`](../../../docs/research/harnesses/lifecycle-events-and-hooks.md), with no verified enforcement spec for OpenAI Codex.
No per-harness YAML files exist for this domain.

## Desired state

- `harnesses/claude-code/permissions-sandbox.yaml` records:
  - Native `permissions.{allow,ask,deny}` rules in `settings.json` and `managed-settings.d/`, noting compound-shell bypass limits on file rules.
  - Built-in OS sandbox integration (`sandbox-runtime` / macOS Seatbelt / Linux bubblewrap) and configurable `denyRead` limits.
- `harnesses/antigravity-cli/permissions-sandbox.yaml` records:
  - Built-in command sandbox (`run_command` default sandboxed mode + `BypassSandbox: true` per-call escape hatch with user approval), `PreToolUse` `force_ask` (bypasses "Always Allow" cache), and temporary `permissionOverrides`.
  - Org/sandbox/SDK fail-closed vs. user/workspace fail-open hook enforcement boundary.
- `harnesses/opencode/permissions-sandbox.yaml` records:
  - Native permission configuration (`opencode.json` permission rules + `permission.ask` hook allowing `allow`/`deny`/`ask`).
  - Sandbox status (`unsupported` or `unverified` per live docs check) and known bypass surfaces.
- `harnesses/codex/permissions-sandbox.yaml` records:
  - Built-in OS sandbox modes (macOS Seatbelt / Linux Landlock, read-only vs. workspace-write vs. full-access), approval policy flags, interactive hook-trust boundary (`--dangerously-bypass-hook-trust`), and `stability`/`feature_flag` qualifiers verified against upstream docs and local `codex` CLI inspection.
- Every `verified` or `partial` enforcement and sandboxing claim carries claim-level `citations[]` pointing to repo-root `sources.yaml` (`git_span`, `web_doc`, or `local_cli` — zero dangling `experiments/` references); `unsupported` entries permit optional citations; `unverified` entries carry zero citations.

## Transition

- Verify permission config keys, approval flags, and OS sandbox options against upstream docs and local CLIs for Claude Code, Antigravity CLI, OpenCode, and Codex.
- Author `harnesses/{claude-code,antigravity-cli,opencode,codex}/permissions-sandbox.yaml` with repo-root `sources.yaml` citations (`git_span`, `web_doc`, `local_cli`).
- Validate all four files offline against `schemas/harness/permissions-sandbox.schema.json` using `check-jsonschema`, `yamllint`, and `scripts/validate-registry.sh`.
