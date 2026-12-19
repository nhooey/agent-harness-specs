# `agent-skills-citena` Design Alignment

Summary of `agent-skills-citena`'s planned architecture and how it aligns with `agent-harness-specs` as a unified compliance-check compiler.

**Historical snapshot:** `citena` has since been split into a standalone Clojure (JVM) Phase 1 repository (`github:nhooey/citena`) exporting authoritative JSON Schemas (`packages.<system>.schemas`) and the `citena` CLI (`packages.<system>.citena`), and `canonical/` and `harnesses/` supersede these discovery notes once populated.

## Current status

- **Design-only (zero sunk cost):** `agent-skills-citena` currently contains only a design document (`DESIGN.md`), with no `Cargo.toml`, `flake.nix`, source code, JSON schemas, or tests yet.
- **Working v1 precedent:** `skill-authoring-skills` already ships Babashka `skill-citations` (`citations.edn` → `citations.lock.json`) with offline Fixed-Output Derivation (FOD) `nix flake check` verification, which `agent-skills-citena` plans to subsume in Rust.
- **Planned crate boundary:**
  - `crates/citena`: skill-agnostic provenance core (nested-envelope anchoring, 4-state drift, `traces_to` ancestry, `disposition: included | omitted | rejected | superseded`, dual `maintainer`/`agent` reasons, `RATIONALE.md`, `PROVENANCE.json`, and `synth.lock.json` FODs for locked LLM synthesis).
  - `crates/agent-skills-citena`: skill-specific projection layer (`SKILL.md`, linter fragments, ablation-ledger staleness checks, and Nix integration).

## Alignment with multi-layer compliance checks

| Capability | Status in `agent-skills-citena` design | Extension needed |
| --- | --- | --- |
| **Provenance chain (`citations` → `rationale` → `check`)** | Designed (`linter_rule` leaf + `traces_to` + `disposition` + dual `reason`) | Generalize `linter_rule` into a typed `check` leaf (`ast_grep`, `command_guard`, `sandbox`, `git_marshal`, `inference_rubric`, `repo_policy`) sharing one rule ID |
| **Skill-suggested defaults and 3-tier YAML placement** | Missing (assumes `nix flake check` + thin edit hooks only) | Add a separate declarative YAML placement/routing overlay keyed by rule ID (`skill default` → `estate override` → `repo override`) |
| **Multi-target emitters consuming `agent-harness-specs`** | Conceptual only (no target formats defined yet) | Add pluggable emitters targeting capability traits from `agent-harness-specs` (plus forge, sandbox, and git-hook capability hierarchies), surfacing enforcement gaps at build time |

## Architectural stance on hooks

`agent-skills-citena`'s design explicitly states that agent hooks should not own or duplicate lint rules—at most, thin hooks trigger Nix-composed linters early.
Separating rule authoring and provenance (`agent-skills-citena`), target capability facts (`agent-harness-specs`), and runtime adapters (`agent-plugin-adapters`) keeps each repository focused on one responsibility.
