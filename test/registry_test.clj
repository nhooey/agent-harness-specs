(ns registry-test
  "Pure unit tests for Malli schemas, referential integrity, and citena report evaluation."
  (:require
   [babashka.fs :as fs]
   [cheshire.core :as json]
   [clojure.string :as string]
   [clojure.test :refer [deftest is testing run-tests]]
   [export-registry :as export-registry]
   [export-schemas :as export-schemas]
   [registry.refs :as refs]
   [registry.validate :as validate]
   [schemas.core :as schemas]))

(def ^:private sample-citation
  {"source_id" "claude-code/docs-hooks"
   "mode" "cite"
   "notes" "Hooks reference."})

(deftest malli-claim-status-and-closed-maps-test
  (testing "verified and partial claims require citations"
    (is (:ok? (schemas/validate :ahs/Claim
                                {"verification_status" "verified"
                                 "citations" [sample-citation]})))
    (is (:ok? (schemas/validate :ahs/Claim
                                {"verification_status" "partial"
                                 "citations" [sample-citation]})))
    (is (not (:ok? (schemas/validate :ahs/Claim
                                     {"verification_status" "verified"}))))
    (is (not (:ok? (schemas/validate :ahs/Claim
                                     {"verification_status" "partial"})))))

  (testing "unverified claims forbid citations; unsupported allows optional citations"
    (is (:ok? (schemas/validate :ahs/Claim
                                {"verification_status" "unverified"})))
    (is (not (:ok? (schemas/validate :ahs/Claim
                                     {"verification_status" "unverified"
                                      "citations" [sample-citation]}))))
    (is (:ok? (schemas/validate :ahs/Claim
                                {"verification_status" "unsupported"})))
    (is (:ok? (schemas/validate :ahs/Claim
                                {"verification_status" "unsupported"
                                 "citations" [{"source_id" "claude-code/docs-hooks"
                                               "mode" "absence"
                                               "notes" "Absent from hooks catalog."}]}))))

  (testing "citena/ manifests map to external schema targets and root paths do not"
    (is (= :external/citena-config (schemas/schema-key-for-path "citena/citena.yaml")))
    (is (= :external/sources (schemas/schema-key-for-path "citena/sources.yaml")))
    (is (= :external/watch (schemas/schema-key-for-path "citena/watch.yaml")))
    (is (= :external/watch-lock (schemas/schema-key-for-path "citena/watch.lock.yaml")))
    (is (nil? (schemas/schema-key-for-path "sources.yaml")))
    (is (nil? (schemas/schema-key-for-path "watch.yaml"))))

  (testing "closed maps reject unknown keys"
    (is (not (:ok? (schemas/validate :ahs/Claim
                                     {"verification_status" "unsupported"
                                      "extra_unknown_key" true}))))
    (is (not (:ok? (schemas/validate :ahs/ExperimentDetails
                                     {"harness" "claude-code"
                                      "harness_version" "1.0.0"
                                      "tier" "zero_llm"
                                      "canary_target" "harnesses/claude-code/tools.yaml#tools.tool.shell"
                                      "unexpected" "nope"})))))

  (testing "ExperimentDetails accepts valid records"
    (is (:ok? (schemas/validate :ahs/ExperimentDetails
                                {"harness" "claude-code"
                                 "harness_version" "1.0.0"
                                 "tier" "zero_llm"
                                 "canary_target" "harnesses/claude-code/tools.yaml#tools.tool.shell"}))))

  (testing "ExperimentSpec validates declarative staging, capture, tmux_steps, and rejects invalid paths"
    (let [valid-spec {"schema_version" 1
                      "id" "agent-plugins-layout"
                      "domain" "plugins"
                      "title" "Probe"
                      "tier" "zero_llm"
                      "harnesses" ["claude-code"]
                      "canary_targets" ["harnesses/claude-code/plugins.yaml#packaging.packaging.agent_plugins_standard"]
                      "witness_id" "shared/exp-agent-plugins-layout"
                      "fixtures" ["agent-plugins-minimal/plugin.json"
                                  {"src" "hook-echo.sh" "dest" "$HOME/bin/hook.sh" "executable" true "template" true}]
                      "symlinks" [{"link" "skills/inroot" "target" "../shared"}]
                      "readonly_paths" ["$TMP_ROOT/ro-store"]
                      "git_init" true
                      "probes" {"claude-code" {"args" ["plugin" "validate" "$WORK_DIR" "--json"]
                                               "pre_commands" [["plugin" "list"]]
                                               "cwd" "$WORK_DIR"
                                               "env" {"CLAUDE_CONFIG_DIR" "$TMP_ROOT/cfg"}
                                               "hook_log" true
                                               "read_files" ["$HOME/.claude.json"]
                                               "read_globs" {"transcript_full" "$HOME/.gemini/antigravity-cli/brain/*/.system_generated/logs/transcript_full.jsonl"}
                                               "sqlite_queries" {"sessions" {"db" "$HOME/.gemini/antigravity-cli/conversations/*.db"
                                                                             "sql" "SELECT COUNT(*) FROM steps"}}
                                               "tmux_steps" [{"action" "wait_pane" "regex" "Ready" "timeout_ms" 5000}
                                                             {"action" "snapshot_pane" "name" "ready_view"}
                                                             {"action" "send_keys" "keys" ["hello" "Enter"]}
                                                             {"action" "wait_file" "path" "$HOME/.gemini/antigravity-cli/brain/*/.system_generated/logs/transcript_full.jsonl" "contains" "CHECKPOINT"}
                                                             {"action" "sleep_ms" "ms" 250}]
                                               "preserve_tmpdir" true
                                               "terminate_after_steps" true
                                               "artifact" "validate_output"
                                               "capture_format" "json"}}
                      "assertions" [{"id" "exit_zero"
                                     "kind" "exit_code"
                                     "target" "validate_output"
                                     "expect" 0}
                                    {"id" "one_hook"
                                     "kind" "json_count"
                                     "target" "validate_output#provides.hooks"
                                     "expect" 1}
                                    {"id" "no_noise"
                                     "kind" "pane_not_regex"
                                     "target" "validate_output"
                                     "expect" "FORBIDDEN"}]}]
      (is (:ok? (schemas/validate :ahs/ExperimentSpec valid-spec)))
      (is (not (:ok? (schemas/validate :ahs/ExperimentSpec (dissoc valid-spec "probes")))))
      (is (not (:ok? (schemas/validate :ahs/ExperimentSpec
                                       (assoc valid-spec "readonly_paths" ["/Users/alice/bad"])))))
      (is (not (:ok? (schemas/validate :ahs/ExperimentSpec
                                       (assoc-in valid-spec ["probes" "claude-code" "tmux_steps"]
                                                 [{"action" "bogus"}]))))))))

(deftest malli-identifier-and-constraint-test
  (testing "trait_id format"
    (is (:ok? (schemas/validate :ahs/TraitId "trait:hook_block_tool")))
    (is (not (:ok? (schemas/validate :ahs/TraitId "hook_block_tool"))))
    (is (not (:ok? (schemas/validate :ahs/TraitId "trait:HookBlock")))))

  (testing "canonical_id format"
    (is (:ok? (schemas/validate :ahs/CanonicalId "tool.pre")))
    (is (:ok? (schemas/validate :ahs/CanonicalId "session.start")))
    (is (not (:ok? (schemas/validate :ahs/CanonicalId "Tool.Pre"))))
    (is (not (:ok? (schemas/validate :ahs/CanonicalId "tool..pre")))))

  (testing "minProperties on ReleaseRange and uniqueItems on NonEmptyStrings"
    (is (not (:ok? (schemas/validate :ahs/ReleaseRange {}))))
    (is (:ok? (schemas/validate :ahs/ReleaseRange {"since" "1.0.0"})))
    (is (:ok? (schemas/validate :ahs/NonEmptyStrings ["a" "b"])))
    (is (not (:ok? (schemas/validate :ahs/NonEmptyStrings ["a" "a"])))))

  (testing "grok-build source_id namespace and nullable verified_local_version"
    (is (:ok? (schemas/validate :ahs/SourceId "grok-build/docs-hooks")))
    (is (:ok? (schemas/validate :ahs/HarnessMeta
                                {"schema_version" 1
                                 "harness" "grok-build"
                                 "display_name" "Grok Build"
                                 "vendor" "xAI"
                                 "binary" "grok"
                                 "verified_local_version" nil
                                 "verified_docs_version" "1.0.45"
                                 "verified_at" "2026-12-28"
                                 "version_source_ids" ["grok-build/src-version"]
                                 "architecture" {"runtime" "Rust CLI"
                                                 "summary" "Terminal coding agent."}
                                 "nav_links" [{"label" "xai-org/grok-build"
                                               "url" "https://github.com/xai-org/grok-build"
                                               "kind" "source_code"}]})))))

(defn- collect-refs
  [node]
  (cond
    (map? node) (into (if-let [r (get node "$ref")] [r] [])
                      (mapcat collect-refs (vals node)))
    (sequential? node) (mapcat collect-refs node)
    :else nil))

(deftest export-json-schemas-test
  (let [exported (schemas/export-json-schemas)]
    (is (= 19 (count exported)))
    (is (contains? exported "common.schema.json"))
    (is (contains? exported "registry.schema.json"))
    (is (contains? exported "registry-index.schema.json"))
    (is (contains? exported "canonical/traits.schema.json"))
    (is (contains? exported "harness/lifecycle.schema.json"))
    (doseq [[rel raw] exported
            :let [doc (json/parse-string raw)
                  defs (get doc "$defs" {})]]
      (testing (str "exported schema invariants: " rel)
        (is (= schemas/json-schema-draft (get doc "$schema")))
        (is (empty? (schemas/find-remote-ids doc)))
        (is (not (string/includes? raw "#/definitions/")))
        (doseq [r (collect-refs doc)]
          (is (string/starts-with? r "#/$defs/") (str rel " ref must be local: " r))
          (is (contains? defs (subs r (count "#/$defs/")))
              (str rel " has dangling $ref: " r)))))))

(deftest write-schemas-atomically-test
  (let [tmp-dir (fs/create-temp-dir {:prefix "ahs-schemas-test-"})]
    (try
      (let [written (export-schemas/write-schemas! (str tmp-dir))
            tmp-leftovers (fs/glob tmp-dir "**.tmp")]
        (is (= 19 (count written)))
        (is (empty? tmp-leftovers))
        (doseq [rel written
                :let [p (fs/path tmp-dir rel)]]
          (is (fs/regular-file? p))
          (is (map? (json/parse-string (slurp (str p)))))))
      (finally
        (fs/delete-tree tmp-dir)))))

(deftest export-registry-build-doc-test
  (let [doc (export-registry/build-registry-doc
             {"canonical/index.yaml" {"schema_version" 1}
              "canonical/tools.yaml" {"side_effect_profiles" {"exec" {"description" "Exec."}
                                                              "read_only" {"description" "Read only."}}
                                      "tools" {"tool.shell" {"side_effect" "exec"}
                                               "tool.file_read" {"side_effect" "read_only"}
                                               "tool.file_search" {"side_effect" "read_only"}}}
              "canonical/lifecycle.yaml" {"hook_modes" ["off" "remind" "review" "block"]
                                          "hook_mode_aliases" {"deny" "block"}
                                          "hook_mode_capabilities"
                                          {"off" {"description" "Off." "any_of_capabilities" []}
                                           "remind" {"description" "Remind." "any_of_capabilities" ["inject_context"]}
                                           "review" {"description" "Review." "any_of_capabilities" ["ask_user" "force_ask"]}
                                           "block" {"description" "Block." "any_of_capabilities" ["block" "veto_stop"]}}}
              "harnesses/claude-code/meta.yaml" {"harness" "claude-code"}
              "harnesses/claude-code/tools.yaml" {"tools" {"tool.shell" {"verification_status" "verified"
                                                                         "mappings" [{"native_name" "Bash"}]}
                                                           "tool.file_read" {"verification_status" "verified"
                                                                             "mappings" [{"native_name" "Read"}]}
                                                           "tool.file_search" {"verification_status" "verified"
                                                                               "mappings" [{"native_name" "Glob"}
                                                                                           {"native_name" "Bash"
                                                                                            "synthetic_predicate" {"argument" "command"
                                                                                                                   "match" "find *"}}]}}
                                                  "hook_tool_aliases" {"tool.shell" ["Bash" "PowerShell"]}}
              "harnesses/claude-code/lifecycle.yaml" {"execution_model" {"wire_schema" {"ask_fallback" "deny"}}
                                                      "events" {"tool.before_execute" {"verification_status" "verified"
                                                                                       "native_name" "PreToolUse"
                                                                                       "capabilities" ["observe" "block" "inject_context"]
                                                                                       "decision_encodings" {"block" "exit 2"
                                                                                                             "inject_context" "stdout"}}}}
              "experiments/plugins/demo/results.yaml" {"schema_version" 1}})]
    (is (= 1 (get doc "schema_version")))
    (is (= ["index" "lifecycle" "tools"] (keys (get doc "canonical"))))
    (is (= ["lifecycle" "meta" "tools"] (keys (get-in doc ["harnesses" "claude-code"]))))
    (is (= ["plugins/demo"] (keys (get doc "experiments"))))
    (is (= ["tool.shell"] (get-in doc ["projections" "side_effect_profiles" "exec" "tool_classes"])))
    (is (= ["Bash" "PowerShell"] (get-in doc ["projections" "side_effect_profiles" "exec" "by_harness" "claude-code"])))
    (is (= ["Glob" "Read"] (get-in doc ["projections" "side_effect_profiles" "read_only" "by_harness" "claude-code"])))
    (is (true? (get-in doc ["projections" "hook_capabilities" "claude-code" "tool.before_execute" "modes" "off" "supported"])))
    (is (true? (get-in doc ["projections" "hook_capabilities" "claude-code" "tool.before_execute" "modes" "remind" "supported"])))
    (is (false? (get-in doc ["projections" "hook_capabilities" "claude-code" "tool.before_execute" "modes" "review" "supported"])))
    (is (= "block" (get-in doc ["projections" "hook_capabilities" "claude-code" "tool.before_execute" "modes" "review" "fallback_mode"])))
    (is (true? (get-in doc ["projections" "hook_capabilities" "claude-code" "tool.before_execute" "modes" "block" "supported"])))))

(deftest export-cli-parse-args-test
  (testing "export-schemas/parse-args"
    (is (= {:ok? true :out-dir "/tmp/schemas"}
           (export-schemas/parse-args ["--out" "/tmp/schemas"])))
    (is (= {:ok? true :out-dir "/tmp/schemas"}
           (export-schemas/parse-args ["--out=/tmp/schemas"])))
    (is (false? (:ok? (export-schemas/parse-args []))))
    (is (false? (:ok? (export-schemas/parse-args ["--out" ""]))))
    (is (false? (:ok? (export-schemas/parse-args ["--out"]))))
    (is (false? (:ok? (export-schemas/parse-args ["--unknown" "x"])))))

  (testing "export-registry/parse-args"
    (is (= {:ok? true :root "." :out "dist/registry.json"}
           (export-registry/parse-args ["--out" "dist/registry.json"])))
    (is (= {:ok? true :root "/tmp/repo" :out "/tmp/out.json"}
           (export-registry/parse-args ["--root" "/tmp/repo" "--out=/tmp/out.json"])))
    (is (false? (:ok? (export-registry/parse-args []))))
    (is (false? (:ok? (export-registry/parse-args ["--root" "" "--out" "x"]))))
    (is (false? (:ok? (export-registry/parse-args ["--out"]))))
    (is (false? (:ok? (export-registry/parse-args ["--unknown" "x"]))))))

(defn- minimal-valid-registry
  []
  {"citena/sources.yaml"
   {"schema_version" 1
    "sources"
    {"claude-code/docs-hooks"
     {"witness" {"kind" "web_doc"
                 "url" "https://example.com/hooks"}}
     "claude-code/changelog"
     {"witness" {"kind" "vcs_file"
                 "repo" "https://github.com/anthropics/claude-code"
                 "rev" "83819c4d3b6d1bb188b5056a7e06dd41c49e0fdf"
                 "path" "CHANGELOG.md"}}}}

   "citena/watch.yaml"
   {"schema_version" 1
    "watch" [{"source_id" "claude-code/changelog"
              "patterns" ["CHANGELOG.md"]}]}

   "canonical/index.yaml"
   {"schema_version" 1
    "traits" {"canonical" "canonical/traits.yaml"
              "canonical_schema" "canonical/traits.schema.json"
              "canonical_malli" "ahs/CanonicalTraits"}
    "domains"
    {"tools" {"title" "Tools"
              "canonical" "canonical/tools.yaml"
              "canonical_schema" "canonical/tools.schema.json"
              "canonical_malli" "ahs/CanonicalTools"
              "harness_leaf" "tools.yaml"
              "harness_schema" "harness/tools.schema.json"
              "harness_malli" "ahs/HarnessTools"}
     "lifecycle" {"title" "Lifecycle"
                  "canonical" "canonical/lifecycle.yaml"
                  "canonical_schema" "canonical/lifecycle.schema.json"
                  "canonical_malli" "ahs/CanonicalLifecycle"
                  "harness_leaf" "lifecycle.yaml"
                  "harness_schema" "harness/lifecycle.schema.json"
                  "harness_malli" "ahs/HarnessLifecycle"}
     "discovery" {"title" "Discovery"
                  "canonical" "canonical/discovery.yaml"
                  "canonical_schema" "canonical/discovery.schema.json"
                  "canonical_malli" "ahs/CanonicalDiscovery"
                  "harness_leaf" "discovery.yaml"
                  "harness_schema" "harness/discovery.schema.json"
                  "harness_malli" "ahs/HarnessDiscovery"}
     "plugins" {"title" "Plugins"
                "canonical" "canonical/plugins.yaml"
                "canonical_schema" "canonical/plugins.schema.json"
                "canonical_malli" "ahs/CanonicalPlugins"
                "harness_leaf" "plugins.yaml"
                "harness_schema" "harness/plugins.schema.json"
                "harness_malli" "ahs/HarnessPlugins"}
     "permissions-sandbox" {"title" "Permissions"
                            "canonical" "canonical/permissions-sandbox.yaml"
                            "canonical_schema" "canonical/permissions-sandbox.schema.json"
                            "canonical_malli" "ahs/CanonicalPermissionsSandbox"
                            "harness_leaf" "permissions-sandbox.yaml"
                            "harness_schema" "harness/permissions-sandbox.schema.json"
                            "harness_malli" "ahs/HarnessPermissionsSandbox"}
     "observability" {"title" "Observability"
                      "canonical" "canonical/observability.yaml"
                      "canonical_schema" "canonical/observability.schema.json"
                      "canonical_malli" "ahs/CanonicalObservability"
                      "harness_leaf" "observability.yaml"
                      "harness_schema" "harness/observability.schema.json"
                      "harness_malli" "ahs/HarnessObservability"}}
    "harnesses"
    {"claude-code" {"meta" "harnesses/claude-code/meta.yaml"}}}

   "canonical/traits.yaml"
   {"schema_version" 1
    "determinism_classes" {"deterministic" {"description" "Deterministic."}}
    "latency_classes" {"inline" {"description" "Inline."}}
    "portable_baseline"
    {"baseline.pre_tool" {"event" "tool.pre"
                          "capabilities" ["block"]
                          "description" "Block tool."}}
    "traits"
    {"trait:hook_block_tool" {"description" "Block tool."
                              "requires" {"events" ["tool.pre"]
                                          "capabilities" ["block"]}
                              "degradation" "Fallback."}}
    "fallback_layers"
    {"hook_gate" {"order" 1
                  "determinism" "deterministic"
                  "latency" "inline"
                  "description" "Hook layer."
                  "binds_to" {"enforcement" ["perm.tool"]
                              "events" ["tool.pre"]}}}}

   "canonical/tools.yaml"
   {"schema_version" 1
    "side_effect_profiles" {"exec" {"description" "Exec."}}
    "argument_slots" {"command" {"description" "Command."}}
    "tools" {"tool.shell" {"side_effect" "exec"
                           "slots" ["command"]
                           "description" "Shell."}}}

   "canonical/lifecycle.yaml"
   {"schema_version" 1
    "hook_modes" ["off" "remind" "review" "block"]
    "hook_mode_aliases" {"deny" "block"}
    "hook_mode_capabilities"
    {"off" {"description" "Off." "any_of_capabilities" []}
     "remind" {"description" "Remind." "any_of_capabilities" ["block"]}
     "review" {"description" "Review." "any_of_capabilities" ["block"]}
     "block" {"description" "Block." "any_of_capabilities" ["block"]}}
    "domains" {"tool" {"description" "Tool."}}
    "boundary_kinds" {"pre" {"description" "Pre."}}
    "capabilities" {"block" {"description" "Block."}}
    "events" {"tool.pre" {"domain" "tool"
                          "boundary_kind" "pre"
                          "synchronous_capable" true
                          "supported_capabilities" ["block"]
                          "associated_trait" "trait:hook_block_tool"
                          "description" "Before tool."}}}

   "canonical/discovery.yaml"
   {"schema_version" 1
    "scopes" {"scope.project" {"description" "Project."}}
    "placeholders" {"$PROJECT_ROOT" {"description" "Project root."}}
    "root_env_overrides" {"CLAUDE_CONFIG_DIR" {"harness" "claude-code"
                                               "replaces" "$HOME/.claude"
                                               "description" "Override."}}
    "artifact_classes" {"artifact.settings" {"description" "Settings."}}
    "traversal_modes" {"fixed" {"description" "Fixed."}}
    "manifest_tiers" {"direct" {"description" "Direct."}}
    "file_formats" {"json" {"description" "JSON."}}
    "rule_triggers" {"always" {"description" "Always."}}
    "collision_modes" {"merge" {"description" "Merge."}}
    "reload_modes" {"restart" {"description" "Restart."}}
    "symlink_attributes" {"follows_symlinks" {"description" "Follows."}}
    "discovery_layers" {"native" {"description" "Native."}}}

   "canonical/plugins.yaml"
   {"schema_version" 1
    "surfaces" {"plugin.hooks" {"description" "Hooks."}}
    "packaging_invariants" {"packaging.manifest" {"description" "Manifest."}}}

   "canonical/permissions-sandbox.yaml"
   {"schema_version" 1
    "decisions" {"deny" {"description" "Deny."}}
    "rule_classes" {"perm.tool" {"fallback_layer" "hook_gate" "description" "Rule."}}
    "sandbox_capabilities" {"sandbox.fs" {"fallback_layer" "hook_gate" "description" "FS."}}
    "bypass_surfaces" {"subshell" {"description" "Subshell."}}}

   "canonical/observability.yaml"
   {"schema_version" 1
    "telemetry_channels" {"telemetry.otel" {"description" "OTel."}}
    "signals" {"signal.tokens" {"description" "Tokens."}}
    "ui_surfaces" {"ui.status" {"description" "Status."}}
    "storage_formats" {"jsonl" {"description" "JSONL."}}
    "subagent_storage_models" {"separate_file" {"description" "Separate."}}
    "transcript_elements" {"transcript.tool_call" {"description" "Tool call."}}
    "persistence_fidelity" {"full" {"description" "Full."}}
    "path_fidelity" {"exact" {"description" "Exact."}}
    "hash_fidelity" {"none" {"description" "None."}}
    "compaction_retention" {"summary" {"description" "Summary."}}
    "capture_priorities" {"p0" {"description" "P0."}}}

   "harnesses/claude-code/meta.yaml"
   {"schema_version" 1
    "harness" "claude-code"
    "version_source_ids" ["claude-code/docs-hooks"]}

   "harnesses/claude-code/tools.yaml"
   {"schema_version" 1
    "harness" "claude-code"
    "tools"
    {"tool.shell" {"verification_status" "verified"
                   "citations" [sample-citation]
                   "mappings" [{"native_name" "Bash"
                                "argument_paths" {"command" "command"}}]}}}

   "harnesses/claude-code/lifecycle.yaml"
   {"schema_version" 1
    "harness" "claude-code"
    "execution_model" {"config_files" ["$PROJECT_ROOT/.claude/settings.json"]
                       "fail_policy" {"default" "fail_open"
                                      "by_scope" {"scope.project" "fail_open"}}}
    "traits" {"trait:hook_block_tool" {"verification_status" "verified"
                                       "citations" [sample-citation]}}
    "events" {"tool.pre" {"verification_status" "verified"
                          "citations" [sample-citation]
                          "native_name" "PreToolUse"
                          "capabilities" ["block"]
                          "decision_encodings" {"block" "exit 2"}}}}

   "harnesses/claude-code/discovery.yaml"
   {"schema_version" 1
    "harness" "claude-code"
    "discovery_layer" "native"
    "root_env_overrides" {"CLAUDE_CONFIG_DIR" {"verification_status" "verified"
                                               "citations" [sample-citation]}}
    "artifacts" {"artifact.settings" {"verification_status" "verified"
                                      "citations" [sample-citation]
                                      "precedence" ["scope.project"]
                                      "collision_mode" "merge"
                                      "reload" "restart"
                                      "locations" [{"verification_status" "verified"
                                                    "citations" [sample-citation]
                                                    "scope" "scope.project"
                                                    "path" "$PROJECT_ROOT/.claude/settings.json"
                                                    "traversal_mode" "fixed"
                                                    "manifest_tier" "direct"
                                                    "file_format" "json"
                                                    "rule_triggers" ["always"]}]}}
    "symlinks" {"follows_symlinks" {"verification_status" "verified"
                                    "citations" [sample-citation]
                                    "value" true}}}

   "harnesses/claude-code/plugins.yaml"
   {"schema_version" 1
    "harness" "claude-code"
    "surfaces" {"plugin.hooks" {"verification_status" "verified"
                                "citations" [sample-citation]}}
    "packaging" {"packaging.manifest" {"verification_status" "verified"
                                       "citations" [sample-citation]
                                       "format" "json"
                                       "scopes" ["scope.project"]}}}

   "harnesses/claude-code/permissions-sandbox.yaml"
   {"schema_version" 1
    "harness" "claude-code"
    "rules" {"perm.tool" {"verification_status" "verified"
                          "citations" [sample-citation]
                          "determinism" "deterministic"
                          "bypass_surfaces" ["subshell"]}}
    "sandbox" {"sandbox.fs" {"verification_status" "verified"
                             "citations" [sample-citation]
                             "determinism" "deterministic"
                             "bypass_surfaces" ["subshell"]}}
    "bypass_surfaces" {"subshell" {"verification_status" "verified"
                                   "citations" [sample-citation]
                                   "applies" true}}}

   "harnesses/claude-code/observability.yaml"
   {"schema_version" 1
    "harness" "claude-code"
    "telemetry" {"telemetry.otel" {"verification_status" "verified"
                                   "citations" [sample-citation]}}
    "signals" {"signal.tokens" {"verification_status" "verified"
                                "citations" [sample-citation]
                                "channels" ["telemetry.otel"]}}
    "ui" {"ui.status" {"verification_status" "verified"
                       "citations" [sample-citation]}}
    "transcript_stores" {"main" {"verification_status" "verified"
                                 "citations" [sample-citation]
                                 "path" "$PROJECT_ROOT/t.jsonl"
                                 "format" "jsonl"
                                 "subagent_storage_model" "separate_file"}}
    "transcript_elements" {"transcript.tool_call" {"verification_status" "verified"
                                                   "citations" [sample-citation]
                                                   "persistence" "full"
                                                   "path_fidelity" "exact"
                                                   "hash_fidelity" "none"
                                                   "stores" ["main"]}}
    "compaction" {"verification_status" "verified"
                  "citations" [sample-citation]
                  "retention" "summary"}
    "live_capture_requirements" [{"verification_status" "verified"
                                  "citations" [sample-citation]
                                  "closes" ["transcript.tool_call"]
                                  "event" "tool.pre"
                                  "tool_class" "tool.shell"
                                  "priority" "p0"
                                  "purpose" "Capture."}]}})

(deftest refs-check-all-test
  (testing "valid minimal registry passes with zero errors"
    (is (= [] (refs/check-all (minimal-valid-registry)))))

  (testing "portable_baseline violation is reported"
    (let [bad (assoc-in (minimal-valid-registry)
                        ["harnesses/claude-code/lifecycle.yaml" "events" "tool.pre" "capabilities"]
                        [])
          errs (refs/check-all bad)]
      (is (some #(string/includes? % "violates baseline.pre_tool") errs))))

  (testing "missing trait in lifecycle.yaml is reported"
    (let [bad (assoc-in (minimal-valid-registry)
                        ["harnesses/claude-code/lifecycle.yaml" "traits"]
                        {})
          errs (refs/check-all bad)]
      (is (some #(string/includes? % "missing trait trait:hook_block_tool") errs))))

  (testing "unused witness in citena/sources.yaml is reported"
    (let [bad (assoc-in (minimal-valid-registry)
                        ["citena/sources.yaml" "sources" "shared/orphan"]
                        {"witness" {"kind" "web_doc"
                                    "url" "https://example.com/orphan"}})
          errs (refs/check-all bad)]
      (is (some #(string/includes? % "citena/sources.yaml: shared/orphan is never referenced") errs))))

  (testing "legacy git_span witness kind and mismatched witness_id are rejected"
    (let [bad (-> (minimal-valid-registry)
                  (assoc-in ["citena/sources.yaml" "sources" "claude-code/changelog" "witness" "kind"]
                            "git_span")
                  (assoc-in ["citena/sources.yaml" "sources" "claude-code/docs-hooks" "witness" "witness_id"]
                            "claude-code/wrong-id"))
          errs (refs/check-all bad)]
      (is (some #(string/includes? % "uses non-public witness kind git_span") errs))
      (is (some #(string/includes? % "witness_id claude-code/wrong-id differs from key") errs))))

  (testing "privacy leak /Users/ or /home/ is reported"
    (let [bad (assoc-in (minimal-valid-registry)
                        ["harnesses/claude-code/meta.yaml" "notes"]
                        "Look at /Users/alice/secret")
          errs (refs/check-all bad)]
      (is (some #(string/includes? % "private host path at notes") errs))))

  (testing "unsupported lifecycle event declaring capabilities is reported"
    (let [bad (-> (minimal-valid-registry)
                  (assoc-in ["harnesses/claude-code/lifecycle.yaml" "events" "tool.pre"]
                            {"verification_status" "unsupported"
                             "native_name" nil
                             "capabilities" ["block"]}))
          errs (refs/check-all bad)]
      (is (some #(string/includes? % "unsupported but declares capabilities or decision encodings") errs))))

  (testing "unknown path placeholder is reported"
    (let [bad (assoc-in (minimal-valid-registry)
                        ["harnesses/claude-code/discovery.yaml" "artifacts" "artifact.settings" "locations" 0 "path"]
                        "$UNKNOWN_VAR/settings.json")
          errs (refs/check-all bad)]
      (is (some #(string/includes? % "unknown path placeholder $UNKNOWN_VAR") errs))))

  (testing "duplicate fallback_layers order is reported"
    (let [bad (assoc-in (minimal-valid-registry)
                        ["canonical/traits.yaml" "fallback_layers" "second_layer"]
                        {"order" 1
                         "determinism" "deterministic"
                         "latency" "inline"
                         "description" "Duplicate order."})
          errs (refs/check-all bad)]
      (is (some #(string/includes? % "fallback layer order 1 is not unique") errs))))

  (testing "hook_mode_aliases collision and unknown capability in hook_mode_capabilities are reported"
    (let [bad (-> (minimal-valid-registry)
                  (assoc-in ["canonical/lifecycle.yaml" "hook_mode_aliases" "review"] "block")
                  (assoc-in ["canonical/lifecycle.yaml" "hook_mode_capabilities" "review" "any_of_capabilities"]
                            ["nonexistent_cap"]))
          errs (refs/check-all bad)]
      (is (some #(string/includes? % "hook_mode_aliases key review collides with canonical hook_modes") errs))
      (is (some #(string/includes? % "unknown capability for hook mode review nonexistent_cap") errs))))

  (testing "experiment spec and ledger cross-reference errors are reported"
    (let [bad (-> (minimal-valid-registry)
                  (assoc "experiments/plugins/sample/spec.yaml"
                         {"schema_version" 1
                          "id" "sample"
                          "domain" "plugins"
                          "title" "Sample"
                          "tier" "zero_llm"
                          "harnesses" ["claude-code"]
                          "canary_targets" ["harnesses/claude-code/missing.yaml#x"]
                          "probes" {"codex" {"args" ["--version"]}}
                          "assertions" [{"id" "ok" "kind" "exit_code" "target" "stdout" "expect" 0}]})
                  (assoc "experiments/plugins/orphan/results.yaml"
                         {"schema_version" 1
                          "entries" [{"observed_at" "2026-12-28T00:00:00Z"
                                      "outcome" "confirmed"
                                      "artifact_hashes" {}
                                      "witness_ids" ["shared/missing"]
                                      "details" {"harness" "unknown-harness"
                                                 "harness_version" "1.0.0"
                                                 "tier" "zero_llm"
                                                 "canary_target" "harnesses/claude-code/plugins.yaml#x"}}]}))
          errs (refs/check-all bad)]
      (is (some #(string/includes? % "missing probe definition for harness claude-code") errs))
      (is (some #(string/includes? % "probe declared for unlisted harness codex") errs))
      (is (some #(string/includes? % "canary_target references missing file harnesses/claude-code/missing.yaml") errs))
      (is (some #(string/includes? % "missing sibling spec experiments/plugins/orphan/spec.yaml") errs))
      (is (some #(string/includes? % "unknown ledger harness unknown-harness") errs))
      (is (some #(string/includes? % "unknown ledger witness_id shared/missing") errs)))))

(deftest evaluate-citena-report-test
  (testing "clean exit 0 full-digest report passes"
    (let [res (validate/evaluate-citena-report
               0
               {"schema_version" 1
                "passed" true
                "strict" true
                "drift_skipped" false
                "exit_code" 0
                "failures" []
                "policy_findings" []
                "unused_witnesses" []
                "drift" {"summary" {"total" 0 "watch_gaps" 0}
                         "results" []
                         "watch_gaps" []}
                "ledgers" []})]
      (is (:ok? res))
      (is (= 0 (:unused res)))
      (is (= 0 (:policy-findings res)))))

  (testing "graph-only report with drift_skipped true is rejected"
    (let [res (validate/evaluate-citena-report
               0
               {"schema_version" 1
                "passed" true
                "strict" true
                "drift_skipped" true
                "exit_code" 0
                "failures" []
                "policy_findings" []
                "unused_witnesses" []
                "drift" {"summary" {"total" 0 "watch_gaps" 0}
                         "results" []
                         "watch_gaps" []}
                "ledgers" []})]
      (is (not (:ok? res)))
      (is (some #(string/includes? % "drift_skipped: true") (:reasons res)))))

  (testing "non-zero exit or unused witnesses are rejected"
    (let [res (validate/evaluate-citena-report
               1
               {"schema_version" 1
                "passed" false
                "strict" true
                "drift_skipped" true
                "exit_code" 1
                "failures" ["unused_witnesses"]
                "policy_findings" [{"code" "policy/unused-witness"
                                    "severity" "error"
                                    "message" "Unused witness for source shared/orphan"
                                    "path" ["sources" "shared/orphan" "witness"]}]
                "unused_witnesses" [{"source_id" "shared/orphan"}]
                "drift" {"summary" {"total" 0 "watch_gaps" 0}
                         "results" []
                         "watch_gaps" []}
                "ledgers" []})]
      (is (not (:ok? res)))
      (is (= 1 (:unused res)))
      (is (= 1 (:policy-findings res)))))

  (testing "top-level errors are rejected"
    (let [res (validate/evaluate-citena-report
               1
               {"ok" false
                "errors" [{"code" "graph/dangling-source"}]})]
      (is (not (:ok? res)))))

  (testing "policy finding errors are rejected even if failures list is empty"
    (let [res (validate/evaluate-citena-report
               1
               {"schema_version" 1
                "passed" false
                "strict" true
                "drift_skipped" true
                "exit_code" 1
                "failures" []
                "policy_findings" [{"code" "policy/non-public-witness"
                                    "severity" "error"
                                    "message" "local_file witness forbidden"}]
                "unused_witnesses" []
                "drift" {"summary" {"total" 0 "watch_gaps" 0}
                         "results" []
                         "watch_gaps" []}
                "ledgers" []})]
      (is (not (:ok? res)))
      (is (= 1 (:policy-findings res)))))

  (testing "non-strict report is rejected"
    (let [res (validate/evaluate-citena-report
               0
               {"schema_version" 1
                "passed" true
                "strict" false
                "drift_skipped" true
                "exit_code" 0
                "failures" []
                "policy_findings" []
                "unused_witnesses" []
                "drift" {"summary" {"total" 0 "watch_gaps" 0}
                         "results" []
                         "watch_gaps" []}
                "ledgers" []})]
      (is (not (:ok? res)))
      (is (some #(string/includes? % "strict: false") (:reasons res)))))

  (testing "watch gaps are rejected"
    (let [res (validate/evaluate-citena-report
               1
               {"schema_version" 1
                "passed" false
                "strict" true
                "drift_skipped" true
                "exit_code" 1
                "failures" ["watch_gaps"]
                "policy_findings" []
                "drift" {"summary" {"total" 0 "watch_gaps" 1}
                         "results" []
                         "watch_gaps" [{"path" "foo.md"}]}
                "ledgers" []})]
      (is (not (:ok? res)))))

  (testing "extract-citations includes meta.yaml version_source_ids"
    (let [extracted (validate/extract-citations
                     [{"tools" {"tool.shell" {"citations" [sample-citation]}}}]
                     [{"version_source_ids" ["claude-code/cli-version"]}])]
      (is (= 2 (count (get extracted "citations"))))
      (is (= #{"claude-code/docs-hooks" "claude-code/cli-version"}
             (set (map #(get % "source_id") (get extracted "citations")))))))

  (testing "nil report is rejected"
    (is (not (:ok? (validate/evaluate-citena-report 2 nil))))))

(defn -main
  [& _args]
  (let [{:keys [fail error]} (run-tests 'registry-test)]
    (when (pos? (+ fail error))
      (System/exit 1))))

(when (= *file* (System/getProperty "babashka.file"))
  (apply -main *command-line-args*))
