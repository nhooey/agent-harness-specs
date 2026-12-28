(ns cli
  "Clean-room tmux-driven experiment runner for agent-harness-specs.
  Pure planning and launch tables live above; thin subprocess and filesystem I/O live below."
  (:require
   [babashka.fs :as fs]
   [babashka.process :as proc]
   [cheshire.core :as json]
   [clojure.string :as string]
   [ledger :as ledger]))

(def ^:private env-allowlist
  ["PATH" "TERM" "LANG" "LC_ALL"])

(def ^:private harness-profiles
  "Data-driven per-harness clean-room launch and binary-resolution profiles."
  {"antigravity-cli"
   {:binaries ["agy-unwrapped" "agy"]
    :extra-env {"AGY_RAW" "1"}
    :base-args ["--no-server"]
    :version-args ["--version"]
    :validate-plugin-args (fn [plugin-dir] ["plugin" "validate" plugin-dir])}

   "claude-code"
   {:binaries ["claude"]
    :extra-env {}
    :base-args ["--ax-screen-reader"]
    :version-args ["--version"]
    :seed-claude-onboarding? true
    :validate-plugin-args (fn [plugin-dir] ["plugin" "validate" plugin-dir])}

   "codex"
   {:binaries ["codex"]
    :extra-env {}
    :base-args ["--no-daemon" "--no-alt-screen" "--dangerously-bypass-hook-trust"]
    :version-args ["--version"]
    :validate-plugin-args (fn [_plugin-dir] ["plugin" "--help"])}

   "opencode"
   {:binaries ["opencode"]
    :extra-env {}
    :base-args ["--standalone"]
    :version-args ["--version"]
    :validate-plugin-args (fn [_plugin-dir] ["plugin" "--help"])}})

(defn build-clean-env
  "Pure clean-room `env -i` allowlist builder.
  Explicitly omits `TMUX`, `TMUX_PANE`, `CLAUDECODE`, `CLAUDE_CODE_*`, `ANTHROPIC_*`,
  `OTEL_*`, `AGY_*`, and `OPENCODE_*` from the parent environment."
  [host-env tmp-root harness]
  (let [profile (get harness-profiles harness)
        kept (into {}
                   (keep (fn [k]
                           (when-let [v (get host-env k)]
                             [k v])))
                   env-allowlist)
        isolated {"HOME" (str tmp-root "/home")
                  "XDG_CONFIG_HOME" (str tmp-root "/config")
                  "XDG_DATA_HOME" (str tmp-root "/data")
                  "XDG_STATE_HOME" (str tmp-root "/state")
                  "CODEX_HOME" (str tmp-root "/codex")
                  "TERM" (or (get kept "TERM") "xterm-256color")
                  "LANG" (or (get kept "LANG") "en_US.UTF-8")}]
    (merge kept isolated (:extra-env profile))))

(defn harness-launch-command
  "Pure command builder for launching `harness` with `binary` and extra `args`."
  [harness binary extra-args]
  (let [profile (get harness-profiles harness)]
    (vec (concat [binary] (:base-args profile) extra-args))))

(defn parse-cli-args
  "Pure CLI flag parser."
  [args]
  (loop [remaining args
         opts {:dry-run? false
               :allow-llm? false
               :update-ledger? false
               :harnesses #{}
               :experiments #{}
               :bins {}
               :root "."}]
    (if (empty? remaining)
      opts
      (let [[flag & more] remaining]
        (case flag
          "--dry-run" (recur more (assoc opts :dry-run? true))
          "--allow-llm" (recur more (assoc opts :allow-llm? true))
          "--update-ledger" (recur more (assoc opts :update-ledger? true))
          "--harness" (recur (rest more) (update opts :harnesses conj (first more)))
          "--experiment" (recur (rest more) (update opts :experiments conj (first more)))
          "--root" (recur (rest more) (assoc opts :root (first more)))
          "--bin" (let [[h p] (string/split (str (first more)) #"=" 2)]
                    (recur (rest more) (assoc-in opts [:bins h] p)))
          (throw (ex-info (str "Unknown flag: " flag) {:flag flag})))))))

(defn- parse-yaml-1-2!
  [path]
  (let [{:keys [exit out err]} (proc/shell {:out :string :err :string :continue true}
                                           "yq" "--output-format=json" "--indent=0" "." (str path))]
    (when-not (zero? exit)
      (throw (ex-info (str "yq failed reading " path ": " err) {:path path})))
    (json/parse-string out)))

(defn- write-yaml-1-2!
  [path data]
  (let [json-str (json/generate-string data)
        {:keys [exit out err]} (proc/shell {:in json-str :out :string :err :string :continue true}
                                           "yq" "--input-format=json" "--output-format=yaml" "--prettyPrint" ".")]
    (when-not (zero? exit)
      (throw (ex-info (str "yq failed emitting YAML for " path ": " err) {:path path})))
    (spit (str path) out)))

(defn- resolve-binary
  [harness bin-overrides]
  (if-let [override (get bin-overrides harness)]
    (when (fs/executable? override) override)
    (some (fn [cand] (some-> (fs/which cand) str))
          (get-in harness-profiles [harness :binaries]))))

(defn- detect-version-isolated!
  [harness binary tmp-root]
  (let [env (build-clean-env (into {} (System/getenv)) tmp-root harness)
        args (get-in harness-profiles [harness :version-args])
        {:keys [exit out err]} (apply proc/shell {:env env :out :string :err :string :continue true}
                                      binary args)]
    (when (zero? exit)
      (some-> (first (remove string/blank? (string/split-lines (str out "\n" err))))
              string/trim
              (as-> line (second (re-find #"(v?\d+(?:\.\d+)+(?:[-+][0-9A-Za-z.-]+)?)" line)))))))

(defn- stage-clean-room!
  [root tmp-root harness spec]
  (doseq [sub ["home" "config" "data" "state" "codex" "work"]]
    (fs/create-dirs (fs/path tmp-root sub)))
  (when (get-in harness-profiles [harness :seed-claude-onboarding?])
    (let [onboarding (fs/path root "experiments" "fixtures" "claude-onboarding.json")]
      (when (fs/regular-file? onboarding)
        (fs/copy onboarding (fs/path tmp-root "home" ".claude.json") {:replace-existing true}))))
  (doseq [rel (get spec "fixtures")]
    (let [src (fs/path root "experiments" "fixtures" rel)
          ;; Strip leading fixture directory prefix so e.g. agent-plugins-minimal/plugin.json -> work/plugin.json
          rel-parts (fs/components rel)
          dest-rel (if (> (count rel-parts) 1)
                     (apply fs/path (rest rel-parts))
                     (fs/path rel))
          dest (fs/path tmp-root "work" dest-rel)]
      (fs/create-dirs (fs/parent dest))
      (fs/copy src dest {:replace-existing true})))
  (str (fs/path tmp-root "work")))

(defn- run-in-isolated-tmux!
  [work-dir env cmd-vec timeout-ms]
  (let [sock (str "agent-harness-exp-" (.pid (java.lang.ProcessHandle/current)) "-" (rand-int 100000))
        done-file (str (fs/path (fs/parent work-dir) "done.rc"))
        escaped (string/join " " (map #(str "'" (string/replace % "'" "'\\''") "'") cmd-vec))
        shell-cmd (str escaped "; printf '%s' $? > '" done-file "'")]
    (try
      (proc/shell {:env env :out :string :err :string :continue true}
                  "tmux" "-L" sock "-f" "/dev/null"
                  "new-session" "-d" "-x" "120" "-y" "40" "-c" work-dir
                  "sh" "-c" shell-cmd)
      (let [deadline (+ (System/currentTimeMillis) timeout-ms)]
        (loop []
          (if (or (fs/regular-file? done-file) (>= (System/currentTimeMillis) deadline))
            (let [{:keys [out]} (proc/shell {:env env :out :string :err :string :continue true}
                                            "tmux" "-L" sock "capture-pane" "-p" "-J" "-S" "-")]
              {:pane (or out "")
               :timed-out? (not (fs/regular-file? done-file))
               :exit-code (when (fs/regular-file? done-file)
                            (parse-long (string/trim (slurp done-file))))})
            (do (Thread/sleep 100) (recur)))))
      (finally
        (proc/shell {:env env :out :string :err :string :continue true}
                    "tmux" "-L" sock "kill-server")))))

(defn- discover-specs
  [root exp-filter]
  (->> (fs/glob root "experiments/*/*/spec.yaml")
       (filter fs/regular-file?)
       sort
       (map (fn [p]
              (let [spec (parse-yaml-1-2! p)
                    slug (str (get spec "domain") "/" (get spec "id"))]
                {:path p :slug slug :spec spec})))
       (filter (fn [{:keys [slug]}]
                 (or (empty? exp-filter) (contains? exp-filter slug))))
       vec))

(defn- run-experiment-for-harness!
  [root opts {:keys [path slug spec]} harness]
  (let [tmp-root (str (fs/create-temp-dir {:prefix "ahs-exp-"}))
        tier (get spec "tier")
        observed-at (str (java.time.Instant/now))
        canary-target (or (first (filter #(string/starts-with? % (str "harnesses/" harness "/"))
                                         (get spec "canary_targets")))
                          (first (get spec "canary_targets")))]
    (try
      (let [binary (resolve-binary harness (:bins opts))]
        (cond
          (nil? binary)
          {:outcome "inconclusive"
           :entry {"observed_at" observed-at
                   "outcome" "inconclusive"
                   "artifact_hashes" {}
                   "reasons" [{"audience" "maintainer" "text" (str "binary not found for " harness)}]
                   "details" {"harness" harness
                              "harness_version" "0.0.0"
                              "tier" tier
                              "canary_target" canary-target}}}

          (and (= tier "single_turn_llm") (not (:allow-llm? opts)))
          {:outcome "inconclusive"
           :entry {"observed_at" observed-at
                   "outcome" "inconclusive"
                   "artifact_hashes" {}
                   "reasons" [{"audience" "maintainer" "text" "requires --allow-llm"}]
                   "details" {"harness" harness
                              "harness_version" (or (detect-version-isolated! harness binary tmp-root) "0.0.0")
                              "tier" tier
                              "canary_target" canary-target}}}

          (:dry-run? opts)
          (let [ver (or (detect-version-isolated! harness binary tmp-root) "0.0.0")]
            (println (str "  [dry-run] " slug " | " harness " (" ver ") -> " binary))
            {:outcome "confirmed" :dry-run? true})

          :else
          (let [work-dir (stage-clean-room! root tmp-root harness spec)
                ver (or (detect-version-isolated! harness binary tmp-root) "0.0.0")
                env (build-clean-env (into {} (System/getenv)) tmp-root harness)
                validate-fn (get-in harness-profiles [harness :validate-plugin-args])
                cmd (into [binary] (validate-fn work-dir))
                {:keys [pane timed-out?]} (run-in-isolated-tmux! work-dir env cmd 15000)
                scrubbed-pane (ledger/scrub-text pane tmp-root)
                observations {:files {"plugin.json" {:exists? (fs/regular-file? (fs/path work-dir "plugin.json"))}}
                              :panes {"validate_output" scrubbed-pane}}
                eval-res (if timed-out?
                           {:outcome "inconclusive"
                            :reasons [{"audience" "maintainer" "text" "tmux probe timed out"}]}
                           (ledger/evaluate-experiment spec harness ver observations))
                entry (cond-> {"observed_at" observed-at
                               "outcome" (:outcome eval-res)
                               "artifact_hashes" {"validate_output" (ledger/sha256-utf8 scrubbed-pane)}
                               "details" {"harness" harness
                                          "harness_version" ver
                                          "tier" tier
                                          "canary_target" canary-target}}
                        (seq (:reasons eval-res)) (assoc "reasons" (:reasons eval-res))
                        (get spec "max_age_days") (assoc "max_age_days" (get spec "max_age_days")))]
            (when (:update-ledger? opts)
              (let [ledger-path (fs/path (fs/parent path) "results.yaml")
                    existing (when (fs/regular-file? ledger-path) (parse-yaml-1-2! ledger-path))
                    merged (ledger/merge-ledger-entry existing
                                                      {:ledger-id slug :description (get spec "title")}
                                                      entry)]
                (write-yaml-1-2! ledger-path merged)))
            (println (str "  [" (:outcome eval-res) "] " slug " | " harness " (" ver ")"))
            {:outcome (:outcome eval-res) :entry entry})))
      (finally
        (fs/delete-tree tmp-root)))))

(defn -main
  [& args]
  (let [opts (parse-cli-args args)
        root (str (fs/canonicalize (:root opts)))
        specs (discover-specs root (:experiments opts))]
    (if (empty? specs)
      (do
        (println "No matching experiment specs found.")
        (System/exit 0))
      (let [outcomes
            (for [exp specs
                  harness (get-in exp [:spec "harnesses"])
                  :when (or (empty? (:harnesses opts)) (contains? (:harnesses opts) harness))]
              (:outcome (run-experiment-for-harness! root opts exp harness)))]
        (System/exit (ledger/outcomes->exit-code outcomes))))))

(when (= *file* (System/getProperty "babashka.file"))
  (apply -main *command-line-args*))
