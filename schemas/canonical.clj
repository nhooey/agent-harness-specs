(ns schemas.canonical
  "Canonical vocabulary, registry index, and experiment Malli schemas."
  (:require
   [schemas.common :as c]))

(def ^:private canonical-path-schema
  [:re #"^canonical/[a-z]+(-[a-z]+)*\.yaml$"])

(def ^:private canonical-schema-path-schema
  [:re #"^canonical/[a-z]+(-[a-z]+)*\.schema\.json$"])

(def ^:private harness-schema-path-schema
  [:re #"^harness/[a-z]+(-[a-z]+)*\.schema\.json$"])

(def ^:private malli-schema-key-schema
  [:re #"^ahs/[A-Z][A-Za-z0-9]+$"])

(def definitions
  "Canonical, index, and experiment Malli schema definitions."
  {:ahs/RegistryIndex
   (c/closed-map
    {:json-schema/title "Registry index (canonical/index.yaml)"}
    [["schema_version" [:ref :ahs/SchemaVersion]]
     ["traits"
      (c/closed-map
       [["canonical" canonical-path-schema]
        ["canonical_schema" canonical-schema-path-schema]
        ["canonical_malli" malli-schema-key-schema]])]
     ["domains"
      (c/map-of {:min 1}
                [:re #"^[a-z]+(-[a-z]+)*$"]
                (c/closed-map
                 [["title" [:ref :ahs/Text]]
                  ["canonical" canonical-path-schema]
                  ["canonical_schema" canonical-schema-path-schema]
                  ["canonical_malli" malli-schema-key-schema]
                  ["harness_leaf" [:re #"^[a-z]+(-[a-z]+)*\.yaml$"]]
                  ["harness_schema" harness-schema-path-schema]
                  ["harness_malli" malli-schema-key-schema]]))]
     ["harnesses"
      (c/map-of {:min 1}
                [:ref :ahs/HarnessId]
                (c/closed-map
                 [["meta" [:re #"^harnesses/[a-z0-9-]+/meta\.yaml$"]]]))]])

   :ahs/PortableBaselineEntry
   (c/closed-map
    [["event" [:ref :ahs/EventId]]
     ["capabilities" (c/unique-vec {:min 1} [:ref :ahs/SnakeId])]
     ["description" [:ref :ahs/Text]]])

   :ahs/TraitRequires
   (c/closed-map
    {:min-properties 1}
    [["events" {:optional true} (c/unique-vec {:min 1} [:ref :ahs/EventId])]
     ["capabilities" {:optional true} (c/unique-vec {:min 1} [:ref :ahs/SnakeId])]
     ["telemetry_channels" {:optional true} (c/unique-vec {:min 1} [:ref :ahs/TelemetryId])]
     ["plugin_surfaces" {:optional true} (c/unique-vec {:min 1} [:ref :ahs/PluginSurfaceId])]])

   :ahs/TraitDefinition
   (c/closed-map
    [["description" [:ref :ahs/Text]]
     ["requires" [:ref :ahs/TraitRequires]]
     ["degradation" [:ref :ahs/Text]]])

   :ahs/FallbackLayerBindsTo
   (c/closed-map
    {:min-properties 1}
    [["enforcement" {:optional true} (c/unique-vec {:min 1} [:ref :ahs/EnforcementId])]
     ["events" {:optional true} (c/unique-vec {:min 1} [:ref :ahs/EventId])]])

   :ahs/FallbackLayer
   (c/closed-map
    [["order" [:int {:min 1}]]
     ["determinism" [:ref :ahs/SnakeId]]
     ["latency" [:ref :ahs/SnakeId]]
     ["description" [:ref :ahs/Text]]
     ["binds_to" {:optional true} [:ref :ahs/FallbackLayerBindsTo]]])

   :ahs/CanonicalTraits
   (c/closed-map
    {:json-schema/title "Capability traits and fallback model (canonical/traits.yaml)"}
    [["schema_version" [:ref :ahs/SchemaVersion]]
     ["determinism_classes" [:ref :ahs/Definitions]]
     ["latency_classes" [:ref :ahs/Definitions]]
     ["portable_baseline" (c/map-of {:min 1} [:re #"^baseline\.[a-z][a-z0-9_]*$"] [:ref :ahs/PortableBaselineEntry])]
     ["traits" (c/map-of {:min 1} [:ref :ahs/TraitId] [:ref :ahs/TraitDefinition])]
     ["fallback_layers" (c/map-of {:min 1} [:ref :ahs/SnakeId] [:ref :ahs/FallbackLayer])]])

   :ahs/CanonicalTool
   (c/closed-map
    [["side_effect" [:ref :ahs/SnakeId]]
     ["slots" (c/unique-vec {:min 1} [:ref :ahs/SnakeId])]
     ["description" [:ref :ahs/Text]]])

   :ahs/CanonicalTools
   (c/closed-map
    {:json-schema/title "Canonical tool taxonomy (canonical/tools.yaml)"}
    [["schema_version" [:ref :ahs/SchemaVersion]]
     ["side_effect_profiles" [:ref :ahs/Definitions]]
     ["argument_slots" [:ref :ahs/Definitions]]
     ["tools" (c/map-of {:min 1} [:ref :ahs/ToolClassId] [:ref :ahs/CanonicalTool])]])

   :ahs/CanonicalEvent
   (c/closed-map
    [["domain" [:ref :ahs/SnakeId]]
     ["boundary_kind" [:ref :ahs/SnakeId]]
     ["synchronous_capable" :boolean]
     ["supported_capabilities" (c/unique-vec {:min 1} [:ref :ahs/SnakeId])]
     ["associated_trait" [:maybe [:ref :ahs/TraitId]]]
     ["description" [:ref :ahs/Text]]])

   :ahs/HookModeCapability
   (c/closed-map
    {:json-schema/description "Canonical capability requirements that satisfy a hook check mode."}
    [["description" [:ref :ahs/Text]]
     ["any_of_capabilities" (c/unique-vec [:ref :ahs/SnakeId])]])

   :ahs/CanonicalLifecycle
   (c/closed-map
    {:json-schema/title "Canonical lifecycle events (canonical/lifecycle.yaml)"}
    [["schema_version" [:ref :ahs/SchemaVersion]]
     ["hook_modes" {:json-schema/description "Canonical hook enforcement modes in increasing strictness order."}
      (c/unique-vec {:min 1} [:ref :ahs/HookMode])]
     ["hook_mode_aliases" {:optional true
                           :json-schema/description "Deprecated legacy mode aliases normalized onto canonical hook_modes."}
      (c/map-of {:min 1} [:ref :ahs/SnakeId] [:ref :ahs/HookMode])]
     ["hook_mode_capabilities" {:json-schema/description "Per-mode capability requirements mapped to canonical lifecycle capabilities."}
      (c/map-of {:min 1} [:ref :ahs/HookMode] [:ref :ahs/HookModeCapability])]
     ["domains" [:ref :ahs/Definitions]]
     ["boundary_kinds" [:ref :ahs/Definitions]]
     ["capabilities" [:ref :ahs/Definitions]]
     ["events" (c/map-of {:min 1} [:re #"^[a-z][a-z0-9_]*\.[a-z][a-z0-9_]*$"] [:ref :ahs/CanonicalEvent])]])

   :ahs/RootEnvOverrideDef
   (c/closed-map
    [["harness" [:ref :ahs/HarnessId]]
     ["replaces" [:ref :ahs/Text]]
     ["description" [:ref :ahs/Text]]])

   :ahs/CanonicalDiscovery
   (c/closed-map
    {:json-schema/title "Canonical scopes and artifacts (canonical/discovery.yaml)"}
    [["schema_version" [:ref :ahs/SchemaVersion]]
     ["scopes" (c/map-of {:min 1} [:ref :ahs/ScopeId] [:ref :ahs/Definition])]
     ["placeholders" (c/map-of {:min 1} [:re #"^\$[A-Z][A-Z0-9_]*$"] [:ref :ahs/Definition])]
     ["root_env_overrides" (c/map-of [:re #"^[A-Z][A-Z0-9_]*$"] [:ref :ahs/RootEnvOverrideDef])]
     ["artifact_classes" (c/map-of {:min 1} [:ref :ahs/ArtifactId] [:ref :ahs/Definition])]
     ["traversal_modes" [:ref :ahs/Definitions]]
     ["manifest_tiers" [:ref :ahs/Definitions]]
     ["file_formats" [:ref :ahs/Definitions]]
     ["rule_triggers" [:ref :ahs/Definitions]]
     ["collision_modes" [:ref :ahs/Definitions]]
     ["reload_modes" [:ref :ahs/Definitions]]
     ["symlink_attributes" [:ref :ahs/Definitions]]
     ["discovery_layers" [:ref :ahs/Definitions]]])

   :ahs/CanonicalPlugins
   (c/closed-map
    {:json-schema/title "Canonical plugin model (canonical/plugins.yaml)"}
    [["schema_version" [:ref :ahs/SchemaVersion]]
     ["surfaces" (c/map-of {:min 1} [:ref :ahs/PluginSurfaceId] [:ref :ahs/Definition])]
     ["packaging_invariants" (c/map-of {:min 1} [:ref :ahs/PackagingId] [:ref :ahs/Definition])]])

   :ahs/EnforcementClass
   (c/closed-map
    [["fallback_layer" {:json-schema/description "canonical/traits.yaml fallback layer."} [:ref :ahs/SnakeId]]
     ["description" [:ref :ahs/Text]]])

   :ahs/CanonicalPermissionsSandbox
   (c/closed-map
    {:json-schema/title "Canonical enforcement and sandboxing (canonical/permissions-sandbox.yaml)"}
    [["schema_version" [:ref :ahs/SchemaVersion]]
     ["decisions" [:ref :ahs/Definitions]]
     ["rule_classes" (c/map-of {:min 1} [:ref :ahs/PermId] [:ref :ahs/EnforcementClass])]
     ["sandbox_capabilities" (c/map-of {:min 1} [:ref :ahs/SandboxId] [:ref :ahs/EnforcementClass])]
     ["bypass_surfaces" [:ref :ahs/Definitions]]])

   :ahs/CanonicalObservability
   (c/closed-map
    {:json-schema/title "Canonical observability and transcripts (canonical/observability.yaml)"}
    [["schema_version" [:ref :ahs/SchemaVersion]]
     ["telemetry_channels" (c/map-of {:min 1} [:ref :ahs/TelemetryId] [:ref :ahs/Definition])]
     ["signals" (c/map-of {:min 1} [:ref :ahs/SignalId] [:ref :ahs/Definition])]
     ["ui_surfaces" (c/map-of {:min 1} [:ref :ahs/UiId] [:ref :ahs/Definition])]
     ["storage_formats" [:ref :ahs/Definitions]]
     ["subagent_storage_models" [:ref :ahs/Definitions]]
     ["transcript_elements" (c/map-of {:min 1} [:ref :ahs/TranscriptElementId] [:ref :ahs/Definition])]
     ["persistence_fidelity" [:ref :ahs/Definitions]]
     ["path_fidelity" [:ref :ahs/Definitions]]
     ["hash_fidelity" [:ref :ahs/Definitions]]
     ["compaction_retention" [:ref :ahs/Definitions]]
     ["capture_priorities" [:ref :ahs/Definitions]]])

   :ahs/FixturePath
   [:re {:json-schema/description "Fixture path relative to experiments/fixtures/."}
    #"^[A-Za-z0-9._-]+(/[A-Za-z0-9._-]+)*$"]

   :ahs/WorkspacePath
   [:re {:json-schema/description "Clean-room path relative to $WORK_DIR or anchored at a runner placeholder ($WORK_DIR, $TMP_ROOT, $HOME, $CODEX_HOME, $XDG_CONFIG_HOME, $XDG_DATA_HOME, $XDG_STATE_HOME, $GROK_HOME, $HOOK_LOG_FILE)."}
    #"^(?:\$(?:WORK_DIR|TMP_ROOT|HOME|CODEX_HOME|XDG_CONFIG_HOME|XDG_DATA_HOME|XDG_STATE_HOME|GROK_HOME|HOOK_LOG_FILE)(?:/[A-Za-z0-9._@-]+)*|(?:(?:\.\./)+|\./)?[A-Za-z0-9._@-]+(?:/[A-Za-z0-9._@-]+)*)$"]

   :ahs/WorkspaceGlob
   [:re {:json-schema/description "Clean-room glob path relative to $WORK_DIR or anchored at a runner placeholder (allowing `*` wildcards)."}
    #"^(?:\$(?:WORK_DIR|TMP_ROOT|HOME|CODEX_HOME|XDG_CONFIG_HOME|XDG_DATA_HOME|XDG_STATE_HOME|GROK_HOME|HOOK_LOG_FILE)(?:/[A-Za-z0-9._@*-]+)*|(?:(?:\.\./)+|\./)?[A-Za-z0-9._@*-]+(?:/[A-Za-z0-9._@*-]+)*)$"]

   :ahs/FixtureMapping
   (c/closed-map
    {:json-schema/description "Structured fixture placement from experiments/fixtures/<src> into a clean-room destination path."}
    [["src" [:ref :ahs/FixturePath]]
     ["dest" [:ref :ahs/WorkspacePath]]
     ["executable" {:optional true :json-schema/description "Mark the staged file executable (chmod +x)."}
      :boolean]
     ["template" {:optional true :json-schema/description "Expand clean-room placeholders (`$WORK_DIR`, `$REAL_WORK_DIR`, `$TMP_ROOT`, `$HOME`, etc.) inside the staged fixture file."}
      :boolean]])

   :ahs/FixtureEntry
   [:or [:ref :ahs/FixturePath] [:ref :ahs/FixtureMapping]]

   :ahs/SymlinkSpec
   (c/closed-map
    {:json-schema/description "Declarative symlink created during clean-room staging."}
    [["link" [:ref :ahs/WorkspacePath]]
     ["target" [:ref :ahs/WorkspacePath]]])

   :ahs/SqliteQuerySpec
   (c/closed-map
    {:json-schema/description "Read-only SQLite query executed via sqlite3 after probe exit."}
    [["db" [:or [:ref :ahs/WorkspacePath] [:ref :ahs/WorkspaceGlob]]]
     ["sql" [:ref :ahs/Text]]])

   :ahs/EnvMap
   (c/map-of {:min 1} [:re #"^[A-Za-z_][A-Za-z0-9_]*$"] [:ref :ahs/Text])

   :ahs/TmuxSendKeysStep
   (c/closed-map
    [["action" [:= "send_keys"]]
     ["keys" [:vector {:min 1} [:ref :ahs/Text]]]
     ["literal" {:optional true} :boolean]])

   :ahs/TmuxWaitFileStep
   (c/closed-map
    [["action" [:= "wait_file"]]
     ["path" [:or [:ref :ahs/WorkspacePath] [:ref :ahs/WorkspaceGlob]]]
     ["contains" {:optional true} [:ref :ahs/Text]]
     ["timeout_ms" {:optional true} [:int {:min 100}]]])

   :ahs/TmuxWaitPaneStep
   (c/closed-map
    [["action" [:= "wait_pane"]]
     ["regex" [:ref :ahs/Text]]
     ["timeout_ms" {:optional true} [:int {:min 100}]]])

   :ahs/TmuxSleepStep
   (c/closed-map
    [["action" [:= "sleep_ms"]]
     ["ms" [:int {:min 10 :max 60000}]]])

   :ahs/TmuxSnapshotPaneStep
   (c/closed-map
    [["action" [:= "snapshot_pane"]]
     ["name" [:ref :ahs/SnakeId]]])

   :ahs/TmuxStep
   [:or
    [:ref :ahs/TmuxSendKeysStep]
    [:ref :ahs/TmuxWaitFileStep]
    [:ref :ahs/TmuxWaitPaneStep]
    [:ref :ahs/TmuxSleepStep]
    [:ref :ahs/TmuxSnapshotPaneStep]]

   :ahs/ExperimentProbe
   (c/closed-map
    {:json-schema/description "Declarative per-harness probe command, workspace staging, and artifact capture configuration."}
    [["args" [:vector {:min 1} [:ref :ahs/Text]]]
     ["pre_commands" {:optional true :json-schema/description "Optional harness CLI commands run sequentially before the main probe."}
      [:vector {:min 1} [:vector {:min 1} [:ref :ahs/Text]]]]
     ["cwd" {:optional true :json-schema/description "Working directory for the probe (defaults to $WORK_DIR)."}
      [:ref :ahs/WorkspacePath]]
     ["env" {:optional true :json-schema/description "Extra environment variables merged onto the clean-room env after placeholder expansion."}
      [:ref :ahs/EnvMap]]
     ["fixtures" {:optional true :json-schema/description "Per-harness fixtures staged after spec-level fixtures."}
      (c/unique-vec {:min 1} [:ref :ahs/FixtureEntry])]
     ["symlinks" {:optional true :json-schema/description "Per-harness symlinks created after spec-level symlinks."}
      [:vector {:min 1} [:ref :ahs/SymlinkSpec]]]
     ["readonly_paths" {:optional true :json-schema/description "Per-harness paths marked read-only (chmod -R a-w) after staging."}
      (c/unique-vec {:min 1} [:ref :ahs/WorkspacePath])]
     ["git_init" {:optional true :json-schema/description "Initialize a clean Git repository in $WORK_DIR before probing."}
      :boolean]
     ["hook_log" {:optional true :json-schema/description "Capture JSONL hook events from $HOOK_LOG_FILE (`true` uses $TMP_ROOT/hook-events.jsonl, or provide a path)."}
      [:or :boolean [:ref :ahs/WorkspacePath]]]
     ["read_files" {:optional true :json-schema/description "Clean-room paths captured into observations[:files] after probe exit."}
      (c/unique-vec {:min 1} [:ref :ahs/WorkspacePath])]
     ["read_globs" {:optional true :json-schema/description "Named glob patterns captured into observations[:files] and observations[:panes] after probe exit (plus `<name>_matches`)."}
      (c/map-of {:min 1} [:ref :ahs/SnakeId] [:ref :ahs/WorkspaceGlob])]
     ["sqlite_queries" {:optional true :json-schema/description "Named sqlite3 queries executed after probe exit into observations[:sqlite]."}
      (c/map-of {:min 1} [:ref :ahs/SnakeId] [:ref :ahs/SqliteQuerySpec])]
     ["tmux_steps" {:optional true :json-schema/description "Interactive tmux steps (launches probe attached to live PTY)."}
      [:vector {:min 1} [:ref :ahs/TmuxStep]]]
     ["preserve_tmpdir" {:optional true :json-schema/description "Preserve host TMPDIR instead of isolating to $TMP_ROOT/tmp when OS Seatbelt profiles require macOS DARWIN_USER_TEMP_DIR."}
      :boolean]
     ["terminate_after_steps" {:optional true :json-schema/description "Complete cleanly after tmux_steps succeed without waiting for the interactive process to exit."}
      :boolean]
     ["artifact" {:optional true :json-schema/description "Captured artifact name (defaults to `stdout`)."}
      [:ref :ahs/SnakeId]]
     ["capture_format" {:optional true :json-schema/description "Stdout parsing mode (`text` or `json`, defaults to `text`)."}
      [:enum "text" "json"]]
     ["use_base_args" {:optional true :json-schema/description "Prepend harness profile base args before probe args (defaults to false)."}
      :boolean]
     ["timeout_ms" {:optional true} [:int {:min 100}]]])

   :ahs/ExperimentAssertion
   (c/closed-map
    [["id" [:ref :ahs/SnakeId]]
     ["kind" [:enum "file_exists" "json_path" "json_count" "yaml_path" "sqlite_query" "pane_regex" "pane_not_regex" "hook_event_log" "exit_code"]]
     ["target" [:ref :ahs/Text]]
     ["expect" [:or :string number? :boolean :nil]]
     ["harnesses" {:optional true} (c/unique-vec {:min 1} [:ref :ahs/HarnessId])]
     ["release_range" {:optional true} [:ref :ahs/ReleaseRange]]
     ["notes" {:optional true} [:ref :ahs/Text]]])

   :ahs/ExperimentSpec
   (c/closed-map
    {:json-schema/title "Declarative experiment spec (experiments/<domain>/<id>/spec.yaml)"}
    [["schema_version" [:ref :ahs/SchemaVersion]]
     ["id" [:ref :ahs/HarnessId]]
     ["domain" [:ref :ahs/DomainSlug]]
     ["title" [:ref :ahs/Text]]
     ["description" {:optional true} [:ref :ahs/Text]]
     ["tier" [:ref :ahs/ExperimentTier]]
     ["harnesses" (c/unique-vec {:min 1} [:ref :ahs/HarnessId])]
     ["canary_targets" {:json-schema/description "Registry claims this experiment confirms or falsifies."}
      (c/unique-vec {:min 1} [:ref :ahs/CanaryTarget])]
     ["witness_id" {:optional true :json-schema/description "Optional citena/sources.yaml experiment witness ID emitted into ledger entries."}
      [:ref :ahs/SourceId]]
     ["fixtures" {:optional true :json-schema/description "Shared fixtures staged before per-harness fixtures."}
      (c/unique-vec {:min 1} [:ref :ahs/FixtureEntry])]
     ["symlinks" {:optional true :json-schema/description "Shared symlinks created during clean-room staging."}
      [:vector {:min 1} [:ref :ahs/SymlinkSpec]]]
     ["readonly_paths" {:optional true :json-schema/description "Shared paths marked read-only (chmod -R a-w) after staging."}
      (c/unique-vec {:min 1} [:ref :ahs/WorkspacePath])]
     ["git_init" {:optional true :json-schema/description "Initialize a clean Git repository in $WORK_DIR before probing."}
      :boolean]
     ["probes" {:json-schema/description "Per-harness declarative probe commands keyed by harness ID."}
      (c/map-of {:min 1} [:ref :ahs/HarnessId] [:ref :ahs/ExperimentProbe])]
     ["assertions" [:vector {:min 1} [:ref :ahs/ExperimentAssertion]]]
     ["max_age_days" {:optional true} [:int {:min 1}]]])

   :ahs/ExperimentDetails
   (c/closed-map
    {:json-schema/title "Harness observation details (pass 2 over citena ObservationEntry.details)"}
    [["harness" [:ref :ahs/HarnessId]]
     ["harness_version" [:ref :ahs/Version]]
     ["tier" [:ref :ahs/ExperimentTier]]
     ["canary_target" [:ref :ahs/CanaryTarget]]
     ["model" {:optional true} [:ref :ahs/Text]]
     ["notes" {:optional true} [:ref :ahs/Text]]])})
