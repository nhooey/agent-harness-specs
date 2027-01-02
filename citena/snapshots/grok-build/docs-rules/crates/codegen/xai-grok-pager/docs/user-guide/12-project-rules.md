# Project Rules (AGENTS.md)

Project rules let you configure Grok per project or directory. By placing an AGENTS.md file in your repository, you can set coding conventions, build instructions, style guides, and any other instructions that Grok should follow when working in that codebase. Startup loading requires folder trust (`--trust` or an interactive grant).

---

## What Are Project Rules?

Project rules are Markdown files that Grok reads and adds to its context. Grok follows their content for every interaction in that tree.

This is the primary mechanism for teaching Grok about your project's conventions, so you need not restate them each session.

---

## Supported File Names
