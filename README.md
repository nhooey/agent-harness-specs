# agent-harness-specs

`agent-harness-specs` is a declarative, data-only specification registry for coding-agent harnesses.
It captures normalized harness capabilities, per-harness profiles, and machine-readable schemas so downstream tools can consume consistent harness metadata.

## Structure

- **`canonical/`:** harness-agnostic concepts, capability definitions, and shared vocabularies.
- **`harnesses/`:** individual coding-agent harness specifications mapped against canonical definitions.
- **`schemas/`:** schemas for validating specification files across the registry.
- **`docs/`:** documentation describing the registry model and conventions.
- **`plans/`:** declarative plans tracking specification work.

## License

Licensed under the [MIT License](LICENSE).
