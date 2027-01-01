(ns experiments-runner-test
  "Pure unit tests for the clean-room experiment runner and 3-state observation ledger emitter."
  (:require
   [babashka.fs :as fs]
   [cli :as cli]
   [clojure.string :as string]
   [clojure.test :refer [deftest is testing run-tests]]
   [ledger :as ledger]))

(deftest clean-env-isolation-test
  (let [host-env {"PATH" "/usr/bin:/bin"
                  "TERM" "xterm-256color"
                  "TMUX" "/tmp/tmux-501/default,123,0"
                  "TMUX_PANE" "%1"
                  "CLAUDECODE" "1"
                  "ANTHROPIC_API_KEY" "sk-secret"
                  "OTEL_EXPORTER_OTLP_ENDPOINT" "http://127.0.0.1:4318"
                  "AGY_SESSION_ID" "host-session"
                  "OPENCODE_SERVER" "http://127.0.0.1:4096"
                  "GROK_HOME" "/tmp/host-grok"
                  "XAI_API_KEY" "xai-secret"}
        env (cli/build-clean-env host-env "/tmp/ahs-exp-123" "antigravity-cli")
        env-extra (cli/build-clean-env host-env "/tmp/ahs-exp-123" "opencode"
                                       {:extra-env {"OPENCODE_CONFIG_DIR" "/tmp/ahs-exp-123/custom"}
                                        :hook-log-file "/tmp/ahs-exp-123/hook-events.jsonl"})
        env-tmpdir (cli/build-clean-env (assoc host-env "TMPDIR" "/var/folders/host/T")
                                        "/tmp/ahs-exp-123" "antigravity-cli"
                                        {:preserve-tmpdir? true})
        env-sys-tmpdir (cli/build-clean-env host-env
                                            "/tmp/ahs-exp-123" "antigravity-cli"
                                            {:preserve-tmpdir? true
                                             :system-tmpdir "/var/folders/darwin/T"})]
    (is (= "/tmp/ahs-exp-123/home" (get env "HOME")))
    (is (= "/tmp/ahs-exp-123/cache" (get env "XDG_CACHE_HOME")))
    (is (= "/tmp/ahs-exp-123/codex" (get env "CODEX_HOME")))
    (is (= "/tmp/ahs-exp-123/grok" (get env "GROK_HOME")))
    (is (= "/tmp/ahs-exp-123/tmp" (get env "TMPDIR")))
    (is (= "/var/folders/host/T" (get env-tmpdir "TMPDIR")))
    (is (= "/var/folders/darwin/T" (get env-sys-tmpdir "TMPDIR")))
    (is (= "1" (get env "AGY_RAW")))
    (is (nil? (get env "TMUX")))
    (is (nil? (get env "TMUX_PANE")))
    (is (nil? (get env "CLAUDECODE")))
    (is (nil? (get env "ANTHROPIC_API_KEY")))
    (is (nil? (get env "OTEL_EXPORTER_OTLP_ENDPOINT")))
    (is (nil? (get env "AGY_SESSION_ID")))
    (is (nil? (get env "OPENCODE_SERVER")))
    (is (nil? (get env "XAI_API_KEY")))
    (is (= "/tmp/ahs-exp-123/custom" (get env-extra "OPENCODE_CONFIG_DIR")))
    (is (= "/tmp/ahs-exp-123/hook-events.jsonl" (get env-extra "HOOK_LOG_FILE")))))

(deftest llm-credential-forwarding-policy-test
  (let [host-env {"ANTHROPIC_API_KEY" "sk-ant-test"
                  "OPENAI_API_KEY" "sk-openai-test"
                  "XAI_API_KEY" "xai-test"}]
    (testing "never forwards credentials when allow-llm? is false"
      (is (= {:env {} :copy-files [] :seed-files []}
             (cli/plan-llm-credentials "antigravity-cli" "/real/home" host-env "/tmp/exp" false)))
      (is (= {:env {} :copy-files [] :seed-files []}
             (cli/plan-llm-credentials "claude-code" "/real/home" host-env "/tmp/exp" false))))

    (testing "copies OAuth token read-only for antigravity-cli only when allow-llm? is true"
      (let [plan (cli/plan-llm-credentials "antigravity-cli" "/real/home" host-env "/tmp/exp" true)]
        (is (= {} (:env plan)))
        (is (= [{:src "/real/home/.gemini/antigravity-cli/antigravity-oauth-token"
                 :dest "/tmp/exp/home/.gemini/antigravity-cli/antigravity-oauth-token"
                 :mode :readonly}]
               (:copy-files plan)))
        (is (= "/tmp/exp/home/.gemini/antigravity-cli/settings.json"
               (:dest (first (:seed-files plan)))))))

    (testing "forwards provider API keys strictly for matching harness when allow-llm? is true"
      (is (= {"ANTHROPIC_API_KEY" "sk-ant-test"}
             (:env (cli/plan-llm-credentials "claude-code" "/real/home" host-env "/tmp/exp" true))))
      (is (= {"OPENAI_API_KEY" "sk-openai-test"}
             (:env (cli/plan-llm-credentials "codex" "/real/home" host-env "/tmp/exp" true))))
      (is (= {"XAI_API_KEY" "xai-test"}
             (:env (cli/plan-llm-credentials "grok-build" "/real/home" host-env "/tmp/exp" true)))))))

(deftest cli-flags-and-domain-filtering-test
  (let [opts (cli/parse-cli-args ["--domain" "plugins" "--domain" "discovery"
                                  "--harness" "codex" "--experiment" "plugins/plugin-hooks-path"
                                  "--dry-run" "--allow-llm" "--update-ledger"
                                  "--root" "/tmp/repo" "--bin" "codex=/opt/codex"])]
    (is (= #{"plugins" "discovery"} (:domains opts)))
    (is (= #{"codex"} (:harnesses opts)))
    (is (= #{"plugins/plugin-hooks-path"} (:experiments opts)))
    (is (true? (:dry-run? opts)))
    (is (true? (:allow-llm? opts)))
    (is (true? (:update-ledger? opts)))
    (is (= "/tmp/repo" (:root opts)))
    (is (= {"codex" "/opt/codex"} (:bins opts))))

  (testing "defaults and unknown flag rejection"
    (is (= {:dry-run? false
            :allow-llm? false
            :update-ledger? false
            :domains #{}
            :harnesses #{}
            :experiments #{}
            :bins {}
            :root "."}
           (cli/parse-cli-args [])))
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #"Unknown option"
                          (cli/parse-cli-args ["--bogus"]))))

  (let [entries [{:slug "plugins/a" :spec {"domain" "plugins"}}
                 {:slug "discovery/b" :spec {"domain" "discovery"}}
                 {:slug "lifecycle/c" :spec {"domain" "lifecycle"}}]]
    (is (= ["plugins/a"]
           (mapv :slug (cli/filter-specs entries {:domains #{"plugins"} :experiments #{}}))))
    (is (= ["discovery/b"]
           (mapv :slug (cli/filter-specs entries {:domains #{"plugins" "discovery"}
                                                  :experiments #{"discovery/b"}}))))))

(deftest staging-planner-test
  (let [env (cli/build-clean-env {} "/tmp/exp" "codex")
        vars (cli/plan-workspace-vars "/tmp/exp" env true "/private/tmp/exp")
        spec {"fixtures" ["agent-plugins-minimal/plugin.json"]
              "symlinks" [{"link" "shared-link" "target" "$TMP_ROOT/outside"}]
              "readonly_paths" ["$TMP_ROOT/ro-store"]
              "git_init" false}
        probe {"fixtures" [{"src" "hook-echo.sh" "dest" "$HOME/bin/hook.sh" "executable" true "template" true}]
               "symlinks" [{"link" "skills/inroot" "target" "../shared"}]
               "readonly_paths" ["ro-plugin" "$TMP_ROOT/ro-store"]
               "git_init" true
               "cwd" "$WORK_DIR/sub"}
        plan (cli/plan-staging spec probe vars)]
    (is (= "/tmp/exp/hook-events.jsonl" (get vars "$HOOK_LOG_FILE")))
    (is (= "/private/tmp/exp/work" (get vars "$REAL_WORK_DIR")))
    (is (= "/private/tmp/exp/home" (get vars "$REAL_HOME")))
    (is (= [{:src "agent-plugins-minimal/plugin.json"
             :dest "/tmp/exp/work/plugin.json"
             :obs-key "plugin.json"
             :executable? false
             :template? false}
            {:src "hook-echo.sh"
             :dest "/tmp/exp/home/bin/hook.sh"
             :obs-key "$HOME/bin/hook.sh"
             :executable? true
             :template? true}]
           (:fixtures plan)))
    (is (= [{:link "/tmp/exp/work/shared-link" :target "/tmp/exp/outside"}
            {:link "/tmp/exp/work/skills/inroot" :target "../shared"}]
           (:symlinks plan)))
    (is (= ["/tmp/exp/ro-store" "/tmp/exp/work/ro-plugin"]
           (:readonly-paths plan)))
    (is (true? (:git-init? plan)))
    (is (= "/tmp/exp/work/sub" (:cwd plan)))))

(deftest harness-launch-and-probe-command-test
  (is (= ["agy-unwrapped" "--no-server" "--version"]
         (cli/harness-launch-command "antigravity-cli" "agy-unwrapped" ["--version"])))
  (is (= ["opencode" "--standalone" "run"]
         (cli/harness-launch-command "opencode" "opencode" ["run"])))
  (is (= ["codex" "--no-daemon" "--no-alt-screen" "--dangerously-bypass-hook-trust"]
         (cli/harness-launch-command "codex" "codex" [])))
  (is (= ["grok" "--no-auto-update" "--version"]
         (cli/harness-launch-command "grok-build" "grok" ["--version"])))
  (is (= ["claude" "--ax-screen-reader"]
         (cli/harness-launch-command "claude-code" "claude" [])))
  (is (= ["claude" "plugin" "validate" "/tmp/work" "--json"]
         (cli/build-probe-command "claude-code" "claude"
                                  {"args" ["plugin" "validate" "$WORK_DIR" "--json"]}
                                  {"$WORK_DIR" "/tmp/work"})))
  (is (= ["agy-unwrapped" "--no-server" "plugin" "validate" "/tmp/work"]
         (cli/build-probe-command "antigravity-cli" "agy-unwrapped"
                                  {"args" ["plugin" "validate" "$WORK_DIR"]
                                   "use_base_args" true}
                                  {"$WORK_DIR" "/tmp/work"})))
  (is (= {"CODEX_HOME" "/tmp/exp/custom" "HOOK_LOG_FILE" "/tmp/exp/h.jsonl"}
         (ledger/expand-env-map {"CODEX_HOME" "$TMP_ROOT/custom"
                                 "HOOK_LOG_FILE" "$HOOK_LOG_FILE"}
                                {"$TMP_ROOT" "/tmp/exp"
                                 "$HOOK_LOG_FILE" "/tmp/exp/h.jsonl"})))
  (is (= "2.5.1" (ledger/normalize-version "opencode v2.5.1\n")))
  (is (= "2.1.358" (ledger/normalize-version "2.1.358 (Claude Code)")))
  (is (= "0.180.0" (ledger/normalize-version "codex-cli 0.180.0")))
  (is (= "1.6.4" (ledger/normalize-version "1.6.4"))))

(deftest privacy-scrub-and-sha256-test
  (let [scrubbed (ledger/scrub-text
                  "ran at 2026-12-28T10:00:00Z by alice@example.com for codex@0.180.0 in /var/folders/x/ahs-exp-1/work and /private/var/folders/x/ahs-exp-1/home/.gemini/config and /Users/alice/.config and /home/bob/.local"
                  ["/var/folders/x/ahs-exp-1" "/private/var/folders/x/ahs-exp-1"])]
    (is (= "ran at <TIMESTAMP> by <EMAIL> for codex@0.180.0 in $TMP_ROOT/work and $TMP_ROOT/home/.gemini/config and $HOME/.config and $HOME/.local" scrubbed)))
  (is (= ["/tmp/exp/home/brain" "*/.system_generated/logs/transcript_full.jsonl"]
         (ledger/split-glob-pattern "/tmp/exp/home/brain/*/.system_generated/logs/transcript_full.jsonl")))
  (is (= ["/tmp/exp/codex/sessions" "*/*/*/rollout-*.jsonl"]
         (ledger/split-glob-pattern "/tmp/exp/codex/sessions/*/*/*/rollout-*.jsonl")))
  (is (= ["/tmp/exp/home" "plain.json"]
         (ledger/split-glob-pattern "/tmp/exp/home/plain.json")))
  (let [tmp (str (fs/create-temp-dir {:prefix "ahs-glob-test-"}))
        hidden-file (str (fs/path tmp "home" ".gemini" "antigravity-cli" "brain" "cid-1" ".system_generated" "logs" "transcript_full.jsonl"))]
    (try
      (fs/create-dirs (fs/parent hidden-file))
      (spit hidden-file "{}\n")
      (is (= [hidden-file]
             (cli/resolve-glob-matches "$HOME/.gemini/antigravity-cli/brain/*/.system_generated/logs/transcript_full.jsonl"
                                       {"$HOME" (str tmp "/home") "$WORK_DIR" (str tmp "/work")})))
      (finally
        (fs/delete-tree tmp))))
  (is (= (ledger/sha256-utf8 "a\nb\n")
         (ledger/sha256-utf8 "a\r\nb\r\n")))
  (is (string/starts-with? (ledger/sha256-utf8 "hello") "sha256:"))
  (is (= 71 (count (ledger/sha256-utf8 "hello")))))

(deftest version-range-gating-test
  (is (:applicable? (ledger/version-in-range? "1.6.1" {"since" "1.5.0" "changed_in" "2.0.0"})))
  (is (not (:applicable? (ledger/version-in-range? "1.4.9" {"since" "1.5.0"}))))
  (is (not (:applicable? (ledger/version-in-range? "2.0.0" {"changed_in" "2.0.0"})))))

(deftest assertions-extended-kinds-test
  (testing "lookup-dot-path distinguishes explicit null from missing keys"
    (is (= {:found? true :value nil}
           (ledger/lookup-dot-path {"manifest" nil} "manifest")))
    (is (= {:found? false}
           (ledger/lookup-dot-path {} "manifest")))
    (is (= {:found? true :value 1}
           (ledger/lookup-dot-path {"components" {"skills" 1}} "components.skills"))))

  (testing "json_path with expect nil confirms explicit null and fails on missing key"
    (let [assertion {"id" "claude_no_manifest"
                     "kind" "json_path"
                     "target" "validate_output#manifest"
                     "expect" nil}]
      (is (= :confirmed
             (:status (ledger/evaluate-assertion assertion "2.1.358"
                                                 {:files {"validate_output" {:exists? true :data {"manifest" nil}}}}))))
      (is (= :changed
             (:status (ledger/evaluate-assertion assertion "2.1.358"
                                                 {:files {"validate_output" {:exists? true :data {}}}}))))))

  (testing "json_count checks array and map sizes"
    (let [assertion {"id" "one_hook"
                     "kind" "json_count"
                     "target" "validate_output#provides.hooks"
                     "expect" 1}]
      (is (= :confirmed
             (:status (ledger/evaluate-assertion assertion "2.1.358"
                                                 {:files {"validate_output" {:exists? true :data {"provides" {"hooks" [{"event" "SessionStart"}]}}}}}))))
      (is (= :changed
             (:status (ledger/evaluate-assertion assertion "2.1.358"
                                                 {:files {"validate_output" {:exists? true :data {"provides" {"hooks" []}}}}}))))))

  (testing "pane_not_regex verifies absence cleanly"
    (let [assertion {"id" "no_claude_md"
                     "kind" "pane_not_regex"
                     "target" "prompt_input"
                     "expect" "CLAUDE_MARKER"}]
      (is (= :confirmed (:status (ledger/evaluate-assertion assertion "0.180.0" {:panes {"prompt_input" "AGENTS_MARKER"}}))))
      (is (= :changed (:status (ledger/evaluate-assertion assertion "0.180.0" {:panes {"prompt_input" "CLAUDE_MARKER"}}))))
      (is (= :inconclusive (:status (ledger/evaluate-assertion assertion "0.180.0" {:panes {}}))))))

  (testing "hook_event_log parses JSONL events and handles empty vs missing logs"
    (let [events (ledger/parse-jsonl "{\"hook_event_name\":\"PreToolUse\",\"tool_name\":\"Bash\"}\n\nnot-json\n")
          assertion {"id" "saw_pre_tool"
                     "kind" "hook_event_log"
                     "target" "hook_event_name"
                     "expect" "PreToolUse"}]
      (is (= 2 (count events)))
      (is (true? (get-in events [1 "_parse_error"])))
      (is (= :confirmed (:status (ledger/evaluate-assertion assertion "2.1.358" {:hooks events}))))
      (is (= :changed (:status (ledger/evaluate-assertion assertion "2.1.358" {:hooks []}))))
      (is (= :inconclusive (:status (ledger/evaluate-assertion assertion "2.1.358" {}))))))

  (testing "sqlite_query supports 1x1 scalar unwrap and multi-row #dot.path lookup"
    (let [rows (ledger/parse-sqlite-json "[{\"cnt\":3}]")
          multi (ledger/parse-sqlite-json "[{\"id\":\"s1\",\"parent_id\":\"p0\"}]")]
      (is (= :confirmed
             (:status (ledger/evaluate-assertion {"id" "count_rows" "kind" "sqlite_query" "target" "q1" "expect" 3}
                                                 "2.5.1" {:sqlite {"q1" rows}}))))
      (is (= :confirmed
             (:status (ledger/evaluate-assertion {"id" "parent_link" "kind" "sqlite_query" "target" "q2#0.parent_id" "expect" "p0"}
                                                 "2.5.1" {:sqlite {"q2" multi}}))))
      (is (= :changed
             (:status (ledger/evaluate-assertion {"id" "parent_link" "kind" "sqlite_query" "target" "q2#0.parent_id" "expect" "p1"}
                                                 "2.5.1" {:sqlite {"q2" multi}}))))))

  (testing "exit_code assertion evaluates confirmed, changed, and inconclusive"
    (let [assertion {"id" "exit_zero"
                     "kind" "exit_code"
                     "target" "validate_output"
                     "expect" 0}]
      (is (= :confirmed (:status (ledger/evaluate-assertion assertion "1.6.4" {:exit-codes {"validate_output" 0}}))))
      (is (= :changed (:status (ledger/evaluate-assertion assertion "1.6.4" {:exit-codes {"validate_output" 1}}))))
      (is (= :inconclusive (:status (ledger/evaluate-assertion assertion "1.6.4" {:exit-codes {}})))))))

(deftest evaluate-experiment-three-state-test
  (let [spec {"assertions"
              [{"id" "manifest_ok"
                "kind" "file_exists"
                "target" "plugin.json"
                "expect" true}
               {"id" "pane_match"
                "kind" "pane_regex"
                "target" "validate_output"
                "expect" "invalid"
                "harnesses" ["claude-code"]
                "release_range" {"since" "2.0.0"}}]}]
    (testing "confirmed when all applicable assertions hold"
      (let [res (ledger/evaluate-experiment spec "claude-code" "2.1.0"
                                            {:files {"plugin.json" {:exists? true}}
                                             :panes {"validate_output" "error: invalid manifest"}})]
        (is (= "confirmed" (:outcome res)))))

    (testing "changed when harness within release_range behaves differently"
      (let [res (ledger/evaluate-experiment spec "claude-code" "2.1.0"
                                            {:files {"plugin.json" {:exists? true}}
                                             :panes {"validate_output" "ok: valid plugin"}})]
        (is (= "changed" (:outcome res)))))

    (testing "inconclusive when harness version is outside release_range"
      (let [res (ledger/evaluate-experiment spec "claude-code" "1.9.0"
                                            {:files {"plugin.json" {:exists? true}}
                                             :panes {"validate_output" "ok"}})]
        (is (= "inconclusive" (:outcome res)))
        (is (some #(string/includes? (get % "text") "version_out_of_range") (:reasons res)))))))

(deftest merge-ledger-persistence-policy-and-exit-codes-test
  (testing "should-persist-ledger? never persists uninstalled binaries or dry runs"
    (is (true? (ledger/should-persist-ledger? {:update-ledger? true :dry-run? false :executed? true :binary-found? true})))
    (is (false? (ledger/should-persist-ledger? {:update-ledger? true :dry-run? false :executed? false :binary-found? false})))
    (is (false? (ledger/should-persist-ledger? {:update-ledger? true :dry-run? true :executed? false :binary-found? true})))
    (is (false? (ledger/should-persist-ledger? {:update-ledger? false :dry-run? false :executed? true :binary-found? true}))))

  (let [e1 {"observed_at" "2026-12-28T00:00:00Z"
            "outcome" "confirmed"
            "artifact_hashes" {"validate_output" (ledger/sha256-utf8 "ok")}
            "details" {"harness" "codex" "harness_version" "0.180.0" "tier" "zero_llm"
                       "canary_target" "harnesses/codex/plugins.yaml#packaging.packaging.agent_plugins_standard"}}
        e2 (assoc e1 "outcome" "changed")
        merged1 (ledger/merge-ledger-entry nil {:ledger-id "plugins/agent-plugins-layout" :description "Test"} e1)
        merged2 (ledger/merge-ledger-entry merged1 {:ledger-id "plugins/agent-plugins-layout"} e2)]
    (is (= 1 (count (get merged2 "entries"))))
    (is (= "changed" (get-in merged2 ["entries" 0 "outcome"]))))

  (is (= 0 (ledger/outcomes->exit-code ["confirmed" "confirmed"])))
  (is (= 1 (ledger/outcomes->exit-code ["confirmed" "changed" "inconclusive"])))
  (is (= 2 (ledger/outcomes->exit-code ["confirmed" "inconclusive"])))
  (is (= 2 (ledger/outcomes->exit-code []))))

(deftest assemble-observations-hook-log-test
  (let [events [{"hookEventName" "PreToolUse" "toolCall" {"name" "run_command"}}
                {"hookEventName" "PostToolUse" "result" "SECRET_RAW_777"}]
        scrubbed "{\"hookEventName\":\"PreToolUse\"}\n{\"hookEventName\":\"PostToolUse\",\"result\":\"SECRET_RAW_777\"}\n"
        obs (cli/assemble-observations
             {:artifact "probe_output"
              :artifact-file {:exists? true :text "DONE"}
              :captured-files {}
              :file-panes {}
              :scrubbed-output "DONE"
              :scrubbed-stdout "DONE"
              :scrubbed-stderr ""
              :scrubbed-pane "DONE"
              :exit-code 0
              :sqlite-obs {}
              :hook-capture {:events events :scrubbed scrubbed}})]
    (is (= events (:hooks obs)))
    (is (= scrubbed (get-in obs [:panes "hook_log"])))
    (is (= events (get-in obs [:files "hook_log" :data])))
    (is (= :confirmed
           (:status (ledger/evaluate-assertion {"id" "saw_post_result"
                                                "kind" "pane_regex"
                                                "target" "hook_log"
                                                "expect" "SECRET_RAW_777"}
                                               "1.6.4" obs))))
    (is (= :confirmed
           (:status (ledger/evaluate-assertion {"id" "two_events"
                                                "kind" "json_count"
                                                "target" "hook_log"
                                                "expect" 2}
                                               "1.6.4" obs))))
    (is (= :confirmed
           (:status (ledger/evaluate-assertion {"id" "second_event_post"
                                                "kind" "json_path"
                                                "target" "hook_log#1.hookEventName"
                                                "expect" "PostToolUse"}
                                               "1.6.4" obs))))))

(defn -main
  [& _args]
  (let [{:keys [fail error]} (run-tests 'experiments-runner-test)]
    (when (pos? (+ fail error))
      (System/exit 1))))

(when (= *file* (System/getProperty "babashka.file"))
  (apply -main *command-line-args*))
