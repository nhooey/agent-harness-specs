//! `list_dir` tool — new architecture (`Tool` trait).
//!
//! This is the new-architecture implementation of the directory listing tool.
//! It reads `Cwd` from `Resources` and `max_output_chars` from its own
//! `Params<ListDirParams>` instead of receiving them via `ToolContext`.
//!
//! Seeds depth-1 children (capped at `MAX_SEED_ITEMS`) before the budgeted deep walk
//! so a fat early sibling cannot starve later top-level dirs (`MAX_GLOBAL_ITEMS`
//! applies only to depth ≥ 2). Then BFS-expands dirs within the char budget
//! (`continue` on fat dirs). When either seed or walk hits its item limit, the
//! agent-visible cutoff notice is emitted (copy unchanged from `main`).
//!
//! Partial-output case: when `walk_truncated` is true, a sibling surfaced by the
//! seed may be listed by name only while its descendants are absent (the walk cap
//! was exhausted inside an earlier sibling). The agent-visible notice copy is
