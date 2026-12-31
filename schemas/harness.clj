(ns schemas.harness
  "Per-harness metadata and six-domain mapping Malli schemas."
  (:require
   [schemas.common :as c]))

(def ^:private snake-ids
  (c/unique-vec {:min 1} [:ref :ahs/SnakeId]))

(def ^:private non-ws-key
  [:re #"^\S+$"])

(def ^:private enforcement-surface-entries
  [["determinism" {:optional true :json-schema/description "canonical/traits.yaml determinism class."}
    [:ref :ahs/SnakeId]]
   ["bypass_surfaces" {:optional true} snake-ids]])

(def definitions
  "Per-harness Malli schema definitions."
  {:ahs/ConfigShape [:enum "flat" "grouped" "code_export"]
   :ahs/FailMode [:enum "fail_open" "fail_closed"]
   :ahs/StringMap (c/map-of {:min 1} non-ws-key [:ref :ahs/Text])

   :ahs/DescribedClaim
   (c/claim-map [["description" [:ref :ahs/Text]]])

   :ahs/HarnessMeta
   (c/closed-map
    {:json-schema/title "Harness metadata (harnesses/<harness>/meta.yaml)"}
    [["schema_version" [:ref :ahs/SchemaVersion]]
     ["harness" [:ref :ahs/HarnessId]]
     ["display_name" [:ref :ahs/Text]]
     ["vendor" [:ref :ahs/Text]]
     ["binary" [:re #"^[a-z][a-z0-9-]*$"]]
     ["process_names" {:optional true :json-schema/description "Observed OS process executable names for status-line and daemon discovery."}
      [:ref :ahs/NonEmptyStrings]]
     ["directories" {:optional true :json-schema/description "Per-user runtime directory templates using canonical/discovery.yaml placeholders."}
      (c/closed-map
       {:min-properties 1}
       [["config" {:optional true} [:ref :ahs/Text]]
        ["data" {:optional true} [:ref :ahs/Text]]
        ["state" {:optional true} [:ref :ahs/Text]]
        ["cache" {:optional true} [:ref :ahs/Text]]])]
     ["verified_local_version" {:json-schema/description "Installed CLI version reported by the binary, or null when verified from upstream source/docs without a local CLI install."}
      [:maybe [:ref :ahs/Version]]]
     ["verified_docs_version" {:json-schema/description "Latest upstream release covered by the cited documentation."}
      [:ref :ahs/Version]]
     ["verified_at" [:ref :ahs/Iso8601]]
     ["version_source_ids" {:json-schema/description "citena/sources.yaml witnesses backing both version pins."}
      (c/unique-vec {:min 1} [:ref :ahs/SourceId])]
     ["architecture"
      (c/closed-map
       [["runtime" [:ref :ahs/Text]]
        ["config_formats" {:optional true}
         (c/unique-vec {:min 1} [:enum "json" "jsonc" "toml" "yaml" "markdown"])]
        ["extension_model" {:optional true} [:ref :ahs/Text]]
        ["summary" [:ref :ahs/Text]]])]
     ["nav_links" [:vector {:min 1} [:ref :ahs/NavLink]]]
     ["notes" {:optional true} [:ref :ahs/Text]]])

   :ahs/ToolMapping
   (c/closed-map
    [["native_name" [:ref :ahs/Text]]
     ["argument_paths" {:optional true :json-schema/description "Canonical argument slot to native argument key path."}
      (c/map-of {:min 1} [:ref :ahs/SnakeId] [:ref :ahs/Text])]
     ["synthetic_predicate" {:optional true :json-schema/description "Detection rule when the class folds into another native tool."}
      (c/closed-map
       [["argument" [:ref :ahs/Text]]
        ["match" [:ref :ahs/Text]]])]
     ["stability" {:optional true} [:ref :ahs/Stability]]
     ["feature_flag" {:optional true} [:ref :ahs/FeatureFlag]]
     ["notes" {:optional true} [:ref :ahs/Text]]])

   :ahs/ToolEntry
   (c/claim-map
    [["mappings" {:json-schema/description "Native tools implementing this class; empty when unsupported."}
      [:vector [:ref :ahs/ToolMapping]]]])

   :ahs/HarnessTools
   (c/harness-doc-map
    {:json-schema/title "Harness tool mappings (harnesses/<harness>/tools.yaml)"}
    [["mcp_naming"
      (c/claim-map
       [["pattern" {:json-schema/description "Native name template using <server> and <tool> placeholders."}
         [:ref :ahs/Text]]])]
     ["tools" {:json-schema/description "One entry per canonical/tools.yaml tool class."}
      (c/map-of {:min 1} [:ref :ahs/ToolClassId] [:ref :ahs/ToolEntry])]
     ["hook_tool_aliases" {:optional true :json-schema/description "Maps canonical tool class IDs to native tool names as reported in hook payloads."}
      (c/map-of {:min 1} [:ref :ahs/ToolClassId] [:ref :ahs/NonEmptyStrings])]
     ["native_only_tools" {:optional true :json-schema/description "Native tools without a canonical class, keyed by native name."}
      (c/map-of non-ws-key [:ref :ahs/DescribedClaim])]])

   :ahs/WireSchema
   (c/closed-map
    {:json-schema/description "Machine-readable hook wire envelope and verdict mapping."}
    [["envelope_style" [:enum "claude_hook_specific" "antigravity_protojson" "codex_hook_specific" "opencode_in_process" "grok_stdin_json"]]
     ["exit_code_block" [:maybe [:int {:min 0}]]]
     ["verdict_map" (c/map-of {:min 1} [:ref :ahs/SnakeId] [:ref :ahs/Text])]
     ["ask_fallback" {:optional true :json-schema/description "Fallback decision when ask_user is unsupported (e.g. Codex no_ask_decision)."}
      [:enum "deny" "allow" "block"]]])

   :ahs/ExecutionModel
   (c/claim-map
    [["config_files" [:ref :ahs/NonEmptyStrings]]
     ["config_shapes" (c/unique-vec {:min 1} [:ref :ahs/ConfigShape])]
     ["handler_types" snake-ids]
     ["wire_protocol"
      (c/closed-map
       [["transport" [:enum "stdin_stdout" "http" "in_process" "mcp"]]
        ["input" [:ref :ahs/Text]]
        ["output" [:ref :ahs/Text]]
        ["block_signal" {:optional true} [:ref :ahs/Text]]])]
     ["wire_schema" {:optional true} [:ref :ahs/WireSchema]]
     ["fail_policy"
      (c/closed-map
       [["default" [:ref :ahs/FailMode]]
        ["by_scope" {:optional true} (c/map-of {:min 1} [:ref :ahs/ScopeId] [:ref :ahs/FailMode])]
        ["notes" {:optional true} [:ref :ahs/Text]]])]
     ["matcher_model" [:enum "regex" "exact" "glob" "code" "none"]]
     ["matcher_syntax" [:ref :ahs/Text]]
     ["timeout_defaults"
      (c/closed-map
       [["default_seconds" [:maybe [:and {:json-schema {:type "number" :exclusiveMinimum 0}} number? [:> 0]]]]
        ["configurable" {:optional true} :boolean]
        ["notes" {:optional true} [:ref :ahs/Text]]])]
     ["hook_env_vars" {:optional true} [:ref :ahs/StringMap]]
     ["multi_hook_semantics"
      (c/closed-map
       [["execution_order" [:ref :ahs/Text]]
        ["decision_precedence" [:ref :ahs/Text]]
        ["mutation_precedence" [:ref :ahs/Text]]])]])

   :ahs/EventMapping
   (c/claim-map
    [["native_name" [:maybe [:ref :ahs/Text]]]
     ["aliases" {:optional true} [:ref :ahs/NonEmptyStrings]]
     ["capabilities" {:optional true} snake-ids]
     ["config_shape" {:optional true} [:ref :ahs/ConfigShape]]
     ["matcher" {:optional true} [:ref :ahs/Text]]
     ["input_paths" {:optional true :json-schema/description "Canonical payload slot to native payload path."}
      [:ref :ahs/StringMap]]
     ["decision_encodings" {:optional true :json-schema/description "Canonical capability verb to native response encoding."}
      [:ref :ahs/StringMap]]
     ["emulation" {:optional true} [:ref :ahs/Text]]])

   :ahs/HarnessExclusive
   (c/claim-map
    [["description" [:ref :ahs/Text]]
     ["nearest_event" {:optional true} [:ref :ahs/EventId]]
     ["capabilities" {:optional true} snake-ids]])

   :ahs/HarnessLifecycle
   (c/harness-doc-map
    {:json-schema/title "Harness hook mappings (harnesses/<harness>/lifecycle.yaml)"}
    [["execution_model" [:ref :ahs/ExecutionModel]]
     ["traits" {:json-schema/description "One entry per canonical/traits.yaml trait."}
      (c/map-of {:min 1} [:ref :ahs/TraitId] [:ref :ahs/Claim])]
     ["events" {:json-schema/description "One entry per canonical/lifecycle.yaml event."}
      (c/map-of {:min 1} [:ref :ahs/EventId] [:ref :ahs/EventMapping])]
     ["harness_exclusives" {:optional true :json-schema/description "Native hooks or events without a canonical counterpart, keyed by native name."}
      (c/map-of non-ws-key [:ref :ahs/HarnessExclusive])]])

   :ahs/InstallMode [:enum "symlink" "copy"]

   :ahs/DiscoveryLocation
   (c/claim-map
    [["scope" [:ref :ahs/ScopeId]]
     ["path" {:json-schema/description "Path template using canonical/discovery.yaml placeholders."}
      [:ref :ahs/Text]]
     ["role" {:optional true :json-schema/description "Machine-readable location role for runtime projection (e.g. skills_dir, plugins_dir, plugins_manifest, marketplace_manifest, preinstall_dir)."}
      [:ref :ahs/SnakeId]]
     ["primary" {:optional true :json-schema/description "Marks the canonical install/write target for this scope when multiple locations share a scope."}
      :boolean]
     ["install_mode" {:optional true :json-schema/description "How runtime artifacts at this location are materialized."}
      [:ref :ahs/InstallMode]]
     ["platforms" {:optional true} (c/unique-vec {:min 1} [:ref :ahs/Platform])]
     ["traversal_mode" {:optional true} [:ref :ahs/SnakeId]]
     ["manifest_tier" {:optional true} [:ref :ahs/SnakeId]]
     ["declared_manifest" {:optional true} [:ref :ahs/Text]]
     ["file_format" {:optional true} [:ref :ahs/SnakeId]]
     ["drop_in_dir" {:optional true} [:ref :ahs/Text]]
     ["rule_triggers" {:optional true} snake-ids]])

   :ahs/DiscoveryArtifact
   (c/claim-map
    [["locations" {:json-schema/description "Discovery locations; empty when the artifact class is unsupported."}
      [:vector [:ref :ahs/DiscoveryLocation]]]
     ["precedence" {:optional true :json-schema/description "Scopes from highest to lowest precedence."}
      (c/unique-vec {:min 1} [:ref :ahs/ScopeId])]
     ["precedence_order" {:optional true :json-schema/description "Structured scope precedence order (highest to lowest) for runtime table projection."}
      (c/unique-vec {:min 1} [:ref :ahs/ScopeId])]
     ["collision_mode" {:optional true} [:ref :ahs/SnakeId]]
     ["reload" {:optional true} [:ref :ahs/SnakeId]]])

   :ahs/HarnessDiscovery
   (c/harness-doc-map
    {:json-schema/title "Harness discovery mappings (harnesses/<harness>/discovery.yaml)"}
    [["discovery_layer" [:ref :ahs/SnakeId]]
     ["external_layers" {:optional true :json-schema/description "Wrappers outside the harness that shape discovery, keyed by wrapper name."}
      (c/map-of non-ws-key [:ref :ahs/DescribedClaim])]
     ["root_env_overrides" {:optional true}
      (c/map-of [:re #"^[A-Z][A-Z0-9_]*$"]
                (c/claim-map [["replaces" {:optional true} [:ref :ahs/Text]]]))]
     ["artifacts" {:json-schema/description "One entry per canonical/discovery.yaml artifact class."}
      (c/map-of {:min 1} [:ref :ahs/ArtifactId] [:ref :ahs/DiscoveryArtifact])]
     ["symlinks" {:json-schema/description "One entry per canonical/discovery.yaml symlink attribute."}
      (c/map-of {:min 1} [:ref :ahs/SnakeId] (c/claim-map [["value" [:maybe :boolean]]]))]])

   :ahs/HarnessPlugins
   (c/harness-doc-map
    {:json-schema/title "Harness plugin mappings (harnesses/<harness>/plugins.yaml)"}
    [["install_mode" {:optional true :json-schema/description "Default plugin installation mode (symlink or copy)."}
      [:ref :ahs/InstallMode]]
     ["surfaces" {:json-schema/description "One entry per canonical/plugins.yaml surface."}
      (c/map-of {:min 1}
                [:ref :ahs/PluginSurfaceId]
                (c/claim-map
                 [["paths" {:optional true :json-schema/description "Plugin-root-relative paths declaring the surface."}
                   [:ref :ahs/NonEmptyStrings]]
                  ["native_name" {:optional true} [:ref :ahs/Text]]]))]
     ["packaging" {:json-schema/description "One entry per canonical/plugins.yaml packaging invariant."}
      (c/map-of {:min 1}
                [:ref :ahs/PackagingId]
                (c/claim-map
                 [["value" {:optional true} [:or :string :boolean :nil]]
                  ["paths" {:optional true :json-schema/description "Structured candidate file paths or entrypoints when multiple paths apply."}
                   [:ref :ahs/NonEmptyStrings]]
                  ["package_exports" {:optional true :json-schema/description "Structured package.json export keys for code-export plugins."}
                   [:ref :ahs/NonEmptyStrings]]
                  ["format" {:optional true} [:ref :ahs/SnakeId]]
                  ["scopes" {:optional true} (c/unique-vec {:min 1} [:ref :ahs/ScopeId])]]))]])

   :ahs/HarnessPermissionsSandbox
   (c/harness-doc-map
    {:json-schema/title "Harness enforcement mappings (harnesses/<harness>/permissions-sandbox.yaml)"}
    [["approval_modes" {:optional true :json-schema/description "Native approval or permission modes, keyed by native name."}
      (c/map-of non-ws-key [:ref :ahs/DescribedClaim])]
     ["rules" {:json-schema/description "One entry per canonical/permissions-sandbox.yaml rule class."}
      (c/map-of {:min 1}
                [:ref :ahs/PermId]
                (c/claim-map
                 (concat enforcement-surface-entries
                         [["native_syntax" {:optional true} [:ref :ahs/Text]]
                          ["config_paths" {:optional true} [:ref :ahs/NonEmptyStrings]]])))]
     ["sandbox" {:json-schema/description "One entry per canonical/permissions-sandbox.yaml sandbox capability."}
      (c/map-of {:min 1}
                [:ref :ahs/SandboxId]
                (c/claim-map
                 (concat enforcement-surface-entries
                         [["mechanism" {:optional true} [:ref :ahs/Text]]
                          ["modes" {:optional true} [:ref :ahs/NonEmptyStrings]]
                          ["platforms" {:optional true} (c/unique-vec {:min 1} [:ref :ahs/Platform])]])))]
     ["bypass_surfaces" {:json-schema/description "One entry per canonical/permissions-sandbox.yaml bypass surface."}
      (c/map-of {:min 1}
                [:ref :ahs/SnakeId]
                (c/claim-map [["applies" [:maybe :boolean]]]))]])

   :ahs/HarnessObservability
   (c/harness-doc-map
    {:json-schema/title "Harness observability mappings (harnesses/<harness>/observability.yaml)"}
    [["telemetry" {:json-schema/description "One entry per canonical telemetry channel."}
      (c/map-of {:min 1}
                [:ref :ahs/TelemetryId]
                (c/claim-map
                 [["native_name" {:optional true} [:ref :ahs/Text]]
                  ["config" {:optional true :json-schema/description "Environment variables, flags, or settings keys enabling the channel."}
                   [:ref :ahs/NonEmptyStrings]]]))]
     ["signals" {:json-schema/description "One entry per canonical signal."}
      (c/map-of {:min 1}
                [:ref :ahs/SignalId]
                (c/claim-map
                 [["native_name" {:optional true} [:ref :ahs/Text]]
                  ["channels" {:optional true} (c/unique-vec {:min 1} [:ref :ahs/TelemetryId])]]))]
     ["ui" {:json-schema/description "One entry per canonical UI surface."}
      (c/map-of {:min 1}
                [:ref :ahs/UiId]
                (c/claim-map [["native_name" {:optional true} [:ref :ahs/Text]]]))]
     ["transcript_stores" {:json-schema/description "On-disk transcript or database stores, keyed by local store name."}
      (c/map-of {:min 1}
                [:ref :ahs/SnakeId]
                (c/claim-map
                 [["path" [:ref :ahs/Text]]
                  ["format" [:ref :ahs/SnakeId]]
                  ["append_only" {:optional true} [:maybe :boolean]]
                  ["truncation" {:optional true} [:ref :ahs/Text]]
                  ["subagent_storage_model" {:optional true} [:ref :ahs/SnakeId]]
                  ["record_types" {:optional true} [:ref :ahs/NonEmptyStrings]]]))]
     ["transcript_elements" {:json-schema/description "One entry per canonical transcript element."}
      (c/map-of {:min 1}
                [:ref :ahs/TranscriptElementId]
                (c/claim-map
                 [["persistence" {:optional true} [:ref :ahs/SnakeId]]
                  ["path_fidelity" {:optional true} [:ref :ahs/SnakeId]]
                  ["hash_fidelity" {:optional true} [:ref :ahs/SnakeId]]
                  ["stores" {:optional true} snake-ids]
                  ["native_marker" {:optional true} [:ref :ahs/Text]]]))]
     ["compaction"
      (c/claim-map
       [["marker" {:optional true} [:ref :ahs/Text]]
        ["retention" {:optional true} [:ref :ahs/SnakeId]]])]
     ["live_capture_requirements"
      [:vector
       (c/claim-map
        [["closes" (c/unique-vec {:min 1} [:ref :ahs/TranscriptElementId])]
         ["event" [:ref :ahs/EventId]]
         ["tool_class" {:optional true} [:ref :ahs/ToolClassId]]
         ["priority" [:ref :ahs/SnakeId]]
         ["purpose" [:ref :ahs/Text]]])]]])})
