# agent-harness-specs

`agent-harness-specs` is a declarative, data-only specification registry for coding-agent harnesses.
It defines canonical harness capabilities, per-harness mappings, validation schemas, and supporting documentation without bundling runtime implementation code.

## Repository layout

- **`canonical/`:** shared harness-agnostic concepts, capabilities, and normalized specification entries.
- **`harnesses/`:** per-harness specification files mapping individual coding agents to canonical definitions.
- **`schemas/`:** machine-readable schemas used to validate canonical and per-harness specification data.
- **`docs/`:** reference documentation and design notes explaining the specification model.
- **`plans/`:** declarative implementation and specification plans for this repository.

## Conventions

- Keep this repository data-only and avoid adding runtime tool code or build wrappers unless explicitly required.
- Write one sentence per line in Markdown files and wrap file paths, CLI flags, commands, and identifiers in backticks.
- Project skills are declared in `.agents/skills.yaml` and reconciled via `direnv` (`.envrc`).
