//! Exclusive flat MCP invocation forms; file documents use canonical keys only.

use std::{
    collections::HashMap,
    fmt,
    path::{Path, PathBuf},
};

use serde::{
    Deserialize, Deserializer, Serialize,
    de::{self, MapAccess, Visitor},
};
use serde_json::Value;

const FIELDS: &[&str] = &["tool_name", "tool_input", "tool_input_file", "file"];
