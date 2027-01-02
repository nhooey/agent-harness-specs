//! Per-command sandboxing: the policy a single child command runs under, the backend that renders
//! it into an OS wrapper, the decoder that turns a denial into a grantable [`violation::Violation`],
//! and the expiring grant store that widens the next policy.
//!
//! Invariants this module upholds, independent of backend:
//! - The daemon process is never confined; only the spawned command is. Nothing here calls the
//!   process-wide `nono` sandbox.
//! - A wrapper failure is a refusal to run, never a silent unsandboxed launch.
//! - Protected paths ([`policy::SandboxPolicy::protected`]) are rendered last by every backend and
//!   are never grantable; a grant inside one is rejected at load and at `with_grant`.
//! - Expiry is evaluated at every policy build through an injected [`grants::Clock`], never at load.

pub mod backend;
pub mod canonical;
pub mod detect;
