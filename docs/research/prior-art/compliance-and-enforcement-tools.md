# Prior Art: Compliance, Sandboxing, Shell Parsing, and Telemetry Tools

Live survey of open-source and native tools across six compliance-enforcement areas, evaluating what eliminates custom code while staying Nix-friendly and offline-capable.

## 1. Shell-command parsing and PreToolUse guards

| Tool / Prior Art | What it replaces or covers | Maturity & Nix-friendliness | Verdict & gaps |
| --- | --- | --- | --- |
| [`brush-parser`](https://github.com/reubeno/brush) ([crates.io](https://crates.io/crates/brush-parser)) | Full Bash/POSIX AST parser in Rust (`0.5.0`); replaces hand-rolled shell tokenizers | Mature Rust crate; builds cleanly offline via Cargo/Nix | **Strong adopt for Rust.** Consolidating shell guards into one Rust binary removes dual Python/Rust tokenizers and cross-language parity tests |
| [`tree-sitter-bash`](https://crates.io/crates/tree-sitter-bash) | Incremental CST parser with Rust and Python bindings | Very mature; in `nixpkgs` | **Fallback:** gives CST nodes rather than resolved Bash word expansions, and breaks Python stdlib-only constraints |
| [`mvdan/sh`](https://github.com/mvdan/sh) | POSIX/Bash/mksh parser in Go (`shfmt`) | Very mature; in `nixpkgs` | **Skip unless writing guards in Go** |
| Python `shlex` | Basic POSIX word splitting | Built into Python stdlib | **Insufficient alone:** does not parse compound commands (`&&`, `\|`, `;`), subshells, or heredocs |
| [`Dippy`](https://github.com/ldayton/Dippy) | Python `PreToolUse` AST-based Bash auto-approver for read-only commands | Active community project | **Reference only:** solves permission fatigue on Claude Code only |
| [`Parry`](https://github.com/vaporif/parry-guard) | Rust hook running local Candle ML models for prompt-injection scanning | Newer Rust tool | **Different problem:** probabilistic prompt-injection defense, not deterministic policy |
| Native `permissions.deny` | Declarative `Read`/`Write`/`Edit`/`Bash` deny rules in Claude Code `settings.json` | Native, zero latency | **Partial adopt** for simple `.env` file blocks; bypassed by compound shell commands and Claude-Code-only |

## 2. macOS TCC and filesystem search scoping

macOS Seatbelt (`sandbox-exec`) evaluates kernel MAC rules **before** userland APIs reach `tccd`, so `(deny file-read* (subpath ...))` returns `EPERM` from the kernel and short-circuits TCC popups regardless of binary, flags, symlinks, globs, or `xargs`.

| Tool / Prior Art | What it replaces or covers | Maturity & Nix-friendliness | Verdict & gaps |
| --- | --- | --- | --- |
| [`agent-safehouse`](https://github.com/eugene1g/agent-safehouse) | macOS-native deny-first Seatbelt wrapper for local coding agents | Active macOS open-source tool; trivial to package in Nix | **Strongest fit for TCC suppression:** blocks TCC roots and secret dirs at the kernel boundary with zero CLI-flag parsing |
| [`sandbox-runtime` (`srt`)](https://github.com/anthropic-experimental/sandbox-runtime) | Anthropic OS-level sandbox (`sandbox-exec` / `bubblewrap`) + network proxy | Official Anthropic open-source project | **High-value adopt:** requires explicit `denyRead` entries for macOS TCC folders |
| [`nono`](https://github.com/nolabs-ai/nono) | Rust capability sandbox using Seatbelt (macOS) + Landlock (Linux) + credential proxy | Active Rust project; Nix-friendly | **Strong cross-platform option** if Linux Landlock parity and credential proxying are also desired |
| Minimal `sandbox-exec` `.sb` profile | ~30-line Seatbelt profile denying `file-read*` on TCC roots | Built into macOS; zero dependencies | **Simplest option:** returns `EPERM` rather than a custom skill hint (pair with a brief skill note if desired) |

## 3. Commit-message, push-mode, and git hook enforcement

| Tool / Prior Art | What it replaces or covers | Maturity & Nix-friendliness | Verdict & gaps |
| --- | --- | --- | --- |
| Native git `pre-push` hook stdin | Receives resolved `<local ref> <local sha> <remote ref> <remote sha>` tuples directly from git | Built into git; zero dependencies | **Adopt for hard push-mode blocks:** eliminates re-implementing refspec and `push.default` resolution in PreToolUse (tradeoff: cannot interactively `ask`) |
| [`gitleaks`](https://github.com/gitleaks/gitleaks) | Staged secret scanner (`gitleaks git --staged`) with custom `.gitleaks.toml` rules | Very mature; `pkgs.gitleaks` in `nixpkgs`, 100% offline | **Adopt as complement** for credential scanning; keep style and repo-privacy checks in `git-marshal commit-msg` |
| [`lefthook`](https://github.com/evilmartians/lefthook) | Parallel Go git hook manager | Very mature; `pkgs.lefthook` in `nixpkgs` | **Repo-local alternative** to custom forwarding hooks |
| [`cachix/git-hooks.nix`](https://github.com/cachix/git-hooks.nix) | Declarative Nix flake module for git hooks wired into `devShells` and `checks` | Mature Nix standard; offline | **Good fit for per-repo devshells** |
| [`gitlint`](https://jorisroovers.com/gitlint) | Python `commit-msg` linter | Mature; in `nixpkgs` | **Weak fit** when a Rust Markdown/commit AST linter (`git-marshal-core`) already exists |
| [`cocogitto`](https://docs.cocogitto.io) / [`commitlint`](https://commitlint.js.org) | Conventional Commits validators | Mature | **Misaligned** when default commit style omits `type(scope):` prefixes |

## 4. Skill linting, token budgets, and cross-harness delivery

| Tool / Prior Art | What it replaces or covers | Maturity & Nix-friendliness | Verdict & gaps |
| --- | --- | --- | --- |
| [`agentskills.io`](https://agentskills.io) / `skills-ref` | Open `SKILL.md` standard and baseline schema validator | Emerging cross-harness standard | **Align schema with it;** does not cover custom layout or startup-budget checks |
| [`agent-ecosystem/skill-validator`](https://github.com/agent-ecosystem/skill-validator) | Go CLI checking `SKILL.md` frontmatter, internal links, forbidden files, and token counts | Active Go CLI; Nix-friendly | **Closest off-the-shelf overlap** with custom skill-lint/budget checkers |
| [`rulesync`](https://github.com/dyoshikawa/rulesync) / [`ruler`](https://github.com/intellectronica/ruler) | Unified Node.js config syncers across coding agents | Active | **Skip when using Nix/Home Manager:** creates a second source of truth |
| Native `AGENTS.md` + `.agents/skills/` | Vendor-neutral instruction and skill directories | Mainstream standard | **Adopt natively** |

## 5. Structured progress reporting and telemetry

| Tool / Prior Art | What it replaces or covers | Maturity & Nix-friendliness | Verdict & gaps |
| --- | --- | --- | --- |
| [`cmux`](https://github.com/manaflow-ai/cmux) `set-progress` / `set-status` | Native sidebar progress bars and status pills | Native to `cmux` | **Major simplification** over custom JSON sidecars and stale-PID cleanup |
| `OSC 9;4` progress escape sequence ([Ghostty docs](https://ghostty.org/docs)) | Standard terminal progress bar sequence supported by Ghostty, `cmux`, iTerm2, Windows Terminal | Zero dependencies; works over SSH | **Adopt in batch runners;** carries `(state, 0..100)` only, not deadline countdowns |
| Claude Code native `statusLine` + OTel | Native statusline JSON + OTLP metrics/logs/traces | Native to Claude Code | **Complementary:** suited for cost/token dashboards rather than cross-harness batch progress |

## 6. Structural code-taste linting

| Tool / Prior Art | What it replaces or covers | Maturity & Nix-friendliness | Verdict & gaps |
| --- | --- | --- | --- |
| [`ast-grep`](https://ast-grep.github.io) (`sg`) | Polyglot Tree-sitter structural linter + `ast-grep test` YAML test runner (includes `tree-sitter-nix`, Python, Rust, TS, Bash) | Very mature; `pkgs.ast-grep` in `nixpkgs`, MIT, offline | **Validated — adopt** for custom structural taste rules (`no-inline-files`, `data-over-control-flow`) |
| [`nixf-diagnose`](https://github.com/nix-community/nixd) / [`statix`](https://github.com/oppiliappan/statix) | Semantic Nix static analysis and anti-pattern checks | Mature; in `nixpkgs`, offline | **Complements only;** no custom YAML policy rules |
| [`ruff`](https://docs.astral.sh/ruff) / [`clippy`](https://github.com/rust-lang/rust-clippy) | Python and Rust semantic linters | Very mature; offline | **Complements only;** do not enforce custom table-refactor taste rules |
