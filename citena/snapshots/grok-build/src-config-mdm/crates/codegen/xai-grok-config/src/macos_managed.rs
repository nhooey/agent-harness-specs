//! macOS MDM managed-preferences layer.
//!
//! Admins push a device profile with standard-base64 (padded) TOML under preference domain `ai.x.grok` (`requirements_toml_base64`).
//! Only admin-*forced* values are read, so a local user can't forge it via their own preference domain.
//! The layer is trusted on every launch, independent of network or cache.
//! Off macOS the layer is `None`.

#[cfg(target_os = "macos")]
const MANAGED_PREFERENCES_DOMAIN: &str = "ai.x.grok";
#[cfg(target_os = "macos")]
const REQUIREMENTS_KEY: &str = "requirements_toml_base64";

/// Synthetic source label for the MDM layer (no file on disk); diagnostics only.
pub const MDM_REQUIREMENTS_SOURCE: &str = "ai.x.grok:requirements_toml_base64";

