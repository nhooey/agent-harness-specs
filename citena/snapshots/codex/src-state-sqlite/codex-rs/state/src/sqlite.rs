//! Shared SQLite connection configuration.
//! New databases use DELETE on NFS and WAL elsewhere.
//! Writable pools preserve existing settings unless managed policy requires DELETE on NFS.
//! Private databases require DELETE on NFS and never make automatic backups.
//! Startup retries SQLITE_BUSY and reports other errors to callers.
//! Schema version checks and migrations share one transaction and retry contention together.
//! The configured logs directory is created and locked only when opening its database.

#![expect(
    clippy::disallowed_methods,
    reason = "this is the centralized SQLite connection shim"
)]

use crate::DbTelemetry;
use crate::migrations::run_migrations;
