//! Agent definition types, parsed from `.grok/agents/*.md` files.
use crate::error::AgentBuildError;
use crate::prompt::context::TemplateOverride;
use crate::prompt::user_message::UserMessageTemplate;
use serde::Deserialize;
use std::collections::HashMap;
use std::path::{Path, PathBuf};
use std::sync::{Mutex, OnceLock};
use strum::{AsRefStr, Display, EnumIter, EnumString, IntoStaticStr};
use xai_grok_tools::implementations::codex;
use xai_grok_tools::implementations::grok_build;
use xai_grok_tools::implementations::grok_build_concise;
use xai_grok_tools::implementations::memory;
use xai_grok_tools::implementations::opencode;
use xai_grok_tools::implementations::search_tool;
