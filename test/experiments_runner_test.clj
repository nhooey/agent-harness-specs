(ns experiments-runner-test
  "Pure unit tests for the clean-room experiment runner and 3-state observation ledger emitter."
  (:require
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
        env (cli/build-clean-env host-env "/tmp/ahs-exp-123" "antigravity-cli")]
    (is (= "/tmp/ahs-exp-123/home" (get env "HOME")))
    (is (= "/tmp/ahs-exp-123/cache" (get env "XDG_CACHE_HOME")))
    (is (= "/tmp/ahs-exp-123/codex" (get env "CODEX_HOME")))
    (is (= "/tmp/ahs-exp-123/grok" (get env "GROK_HOME")))
    (is (= "/tmp/ahs-exp-123/tmp" (get env "TMPDIR")))
    (is (= "1" (get env "AGY_RAW")))
    (is (nil? (get env "TMUX")))
    (is (nil? (get env "TMUX_PANE")))
    (is (nil? (get env "CLAUDECODE")))
    (is (nil? (get env "ANTHROPIC_API_KEY")))
    (is (nil? (get env "OTEL_EXPORTER_OTLP_ENDPOINT")))
    (is (nil? (get env "AGY_SESSION_ID")))
    (is (nil? (get env "OPENCODE_SERVER")))
    (is (nil? (get env "XAI_API_KEY")))))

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
  (is (= "2.5.1" (ledger/normalize-version "opencode v2.5.1\n")))
  (is (= "2.1.358" (ledger/normalize-version "2.1.358 (Claude Code)")))
  (is (= "0.180.0" (ledger/normalize-version "codex-cli 0.180.0")))
  (is (= "1.6.4" (ledger/normalize-version "1.6.4"))))

(deftest privacy-scrub-and-sha256-test
  (let [scrubbed (ledger/scrub-text
                  "ran at 2026-12-28T10:00:00Z in /var/folders/x/ahs-exp-1/work and /private/var/folders/x/ahs-exp-1/home and /Users/alice/.config"
                  ["/var/folders/x/ahs-exp-1" "/private/var/folders/x/ahs-exp-1"])]
    (is (= "ran at <TIMESTAMP> in $TMP_ROOT/work and $TMP_ROOT/home and $HOME/.config" scrubbed)))
  (is (= (ledger/sha256-utf8 "a\nb\n")
         (ledger/sha256-utf8 "a\r\nb\r\n")))
  (is (string/starts-with? (ledger/sha256-utf8 "hello") "sha256:"))
  (is (= 71 (count (ledger/sha256-utf8 "hello")))))

(deftest version-range-gating-test
  (is (:applicable? (ledger/version-in-range? "1.6.1" {"since" "1.5.0" "changed_in" "2.0.0"})))
  (is (not (:applicable? (ledger/version-in-range? "1.4.9" {"since" "1.5.0"}))))
  (is (not (:applicable? (ledger/version-in-range? "2.0.0" {"changed_in" "2.0.0"})))))

(deftest json-path-null-vs-missing-and-exit-code-test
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

(deftest merge-ledger-and-exit-codes-test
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

(defn -main
  [& _args]
  (let [{:keys [fail error]} (run-tests 'experiments-runner-test)]
    (when (pos? (+ fail error))
      (System/exit 1))))

(when (= *file* (System/getProperty "babashka.file"))
  (apply -main *command-line-args*))
