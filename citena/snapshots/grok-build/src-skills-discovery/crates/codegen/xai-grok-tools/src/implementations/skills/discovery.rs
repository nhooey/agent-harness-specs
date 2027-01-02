//! SKILL.md filesystem discovery and parsing.
//!
//! Provides `discover_skills_for_paths()` for dynamic mid-session discovery
//! and the shared parsing primitives (`parse_skill_files`, `find_skill_paths`,
//! frontmatter parsing) used by both startup and dynamic discovery.

use std::collections::HashSet;
use std::io::{BufRead, BufReader};
use std::path::{Path, PathBuf};

use super::skill::extract_skill_body;
use super::types::{SkillInfo, SkillScope};
use crate::types::compat::CompatConfig;

pub const MAX_DESCRIPTION_LEN: usize = 1024;
