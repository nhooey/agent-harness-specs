(ns cli
  "Clean-room tmux-driven experiment runner for agent-harness-specs.
  Pure planning and launch tables live above; thin subprocess and filesystem I/O live below."
  (:require
   [babashka.fs :as fs]
   [babashka.process :as proc]
   [cheshire.core :as json]
   [clojure.string :as string]
   [ledger :as ledger])
  (:import
   [java.time Instant]
   [java.time.temporal ChronoUnit]))

(def ^:private env-allowlist
  ["PATH" "TERM" "LANG" "LC_ALL"])

(def ^:private harness-profiles
  "Data-driven per-harness clean-room launch and binary-resolution profiles."
  {"antigravity-cli"
   {:binaries ["agy-unwrapped" "agy"]
    :extra-env {"AGY_RAW" "1"}
    :base-args ["--no-server"]
    :version-args ["--version"]}

   "claude-code"
   {:binaries ["claude"]
    :extra-env {}
    :base-args ["--ax-screen-reader"]
    :version-args ["--version"]
    :seed-claude-onboarding? true}

   "codex"
   {:binaries ["codex"]
    :extra-env {}
    :base-args ["--no-daemon" "--no-alt-screen" "--dangerously-bypass-hook-trust"]
    :version-args ["--version"]}

   "grok-build"
   {:binaries ["grok"]
    :extra-env {}
    :base-args ["--no-auto-update"]
    :version-args ["--version"]}

   "opencode"
   {:binaries ["opencode"]
    :extra-env {}
    :base-args ["--standalone"]
    :version-args ["--version"]}})

(defn build-clean-env
  "Pure clean-room `env -i` allowlist builder.
  Explicitly omits `TMUX`, `TMUX_PANE`, `CLAUDECODE`, `CLAUDE_CODE_*`, `ANTHROPIC_*`,
  `OTEL_*`, `AGY_*`, `OPENCODE_*`, `GROK_*`, and `XAI_*` from the parent environment."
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
                  "XDG_CACHE_HOME" (str tmp-root "/cache")
                  "XDG_STATE_HOME" (str tmp-root "/state")
                  "CODEX_HOME" (str tmp-root "/codex")
                  "GROK_HOME" (str tmp-root "/grok")
                  "TMPDIR" (str tmp-root "/tmp")
                  "TERM" (or (get kept "TERM") "xterm-256color")
                  "LANG" (or (get kept "LANG") "en_US.UTF-8")}]
    (merge kept isolated (:extra-env profile))))

(defn harness-launch-command
  "Pure command builder for launching `harness` with `binary` and extra `args`."
  [harness binary extra-args]
  (let [profile (get harness-profiles harness)]
    (vec (concat [binary] (:base-args profile) extra-args))))

(defn build-probe-command
  "Pure probe command builder from a declarative `spec.yaml` probe definition."
  [harness binary probe-spec vars]
  (let [expanded (ledger/expand-probe-args (get probe-spec "args") vars)]
    (if (true? (get probe-spec "use_base_args"))
      (harness-launch-command harness binary expanded)
      (into [binary] expanded))))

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
    (spit (str path) (str (string/trim-newline out) "\n"))))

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
      (ledger/normalize-version (str out "\n" err)))))

(defn- stage-clean-room!
  [root tmp-root harness spec]
  (doseq [sub ["home" "config" "data" "cache" "state" "codex" "grok" "tmp" "work"]]
    (fs/create-dirs (fs/path tmp-root sub)))
  (when (get-in harness-profiles [harness :seed-claude-onboarding?])
    (let [onboarding (fs/path root "experiments" "fixtures" "claude-onboarding.json")]
      (when (fs/regular-file? onboarding)
        (fs/copy onboarding (fs/path tmp-root "home" ".claude.json") {:replace-existing true}))))
  (let [staged-paths
        (vec
         (for [rel (get spec "fixtures")]
           (let [src (fs/path root "experiments" "fixtures" rel)
                 ;; Strip leading fixture directory prefix so e.g. agent-plugins-minimal/plugin.json -> work/plugin.json
                 rel-parts (fs/components rel)
                 dest-rel (if (> (count rel-parts) 1)
                            (apply fs/path (rest rel-parts))
                            (fs/path rel))
                 dest (fs/path tmp-root "work" dest-rel)]
             (fs/create-dirs (fs/parent dest))
             (fs/copy src dest {:replace-existing true})
             (str dest-rel))))]
    {:work-dir (str (fs/path tmp-root "work"))
     :staged-paths staged-paths}))

(defn- shell-quote
  [s]
  (str "'" (string/replace (str s) "'" "'\\''") "'"))

(defn- run-in-isolated-tmux!
  [tmp-root work-dir env cmd-vec timeout-ms]
  (let [sock (str "agent-harness-exp-" (.pid (java.lang.ProcessHandle/current)) "-" (rand-int 100000))
        out-file (str (fs/path tmp-root "probe.out"))
        err-file (str (fs/path tmp-root "probe.err"))
        done-file (str (fs/path tmp-root "done.rc"))
        escaped (string/join " " (map shell-quote cmd-vec))
        shell-cmd (str escaped
                       " > " (shell-quote out-file)
                       " 2> " (shell-quote err-file)
                       "; rc=$?; cat " (shell-quote out-file) " " (shell-quote err-file)
                       "; printf '%s' \"$rc\" > " (shell-quote done-file))]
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
               :stdout (if (fs/regular-file? out-file) (slurp out-file) "")
               :stderr (if (fs/regular-file? err-file) (slurp err-file) "")
               :timed-out? (not (fs/regular-file? done-file))
               :exit-code (when (fs/regular-file? done-file)
                            (parse-long (string/trim (slurp done-file))))})
            (do (Thread/sleep 50) (recur)))))
      (finally
        (proc/shell {:env env :out :string :err :string :continue true}
                    "tmux" "-L" sock "kill-server")))))

(defn- load-staged-file-observations
  [work-dir staged-paths]
  (into {}
        (map (fn [rel]
               (let [p (fs/path work-dir rel)
                     exists? (fs/regular-file? p)
                     parsed (when (and exists? (string/ends-with? rel ".json"))
                              (try (json/parse-string (slurp (str p)))
                                   (catch Exception _ nil)))]
                 [rel (cond-> {:exists? exists?}
                        (some? parsed) (assoc :data parsed))])))
        staged-paths))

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

(defn- now-iso-seconds
  []
  (str (.truncatedTo (Instant/now) ChronoUnit/SECONDS)))

(defn- build-ledger-entry
  [{:keys [harness ver tier canary-target observed-at outcome artifact-hashes reasons spec]}]
  (cond-> {"id" (str harness "@" ver)
           "subject" canary-target
           "observed_at" observed-at
           "outcome" outcome
           "artifact_hashes" artifact-hashes
           "details" {"harness" harness
                      "harness_version" ver
                      "tier" tier
                      "canary_target" canary-target}}
    (seq reasons) (assoc "reasons" reasons)
    (get spec "witness_id") (assoc "witness_ids" [(get spec "witness_id")])
    (get spec "max_age_days") (assoc "max_age_days" (get spec "max_age_days"))))

(defn- persist-ledger!
  [spec-path slug spec entry]
  (let [ledger-path (fs/path (fs/parent spec-path) "results.yaml")
        existing (when (fs/regular-file? ledger-path) (parse-yaml-1-2! ledger-path))
        merged (ledger/merge-ledger-entry existing
                                          {:ledger-id slug :description (get spec "title")}
                                          entry)]
    (write-yaml-1-2! ledger-path merged)))

(defn- run-experiment-for-harness!
  [root opts {:keys [path slug spec]} harness]
  (let [tmp-root (str (fs/create-temp-dir {:prefix "ahs-exp-"}))
        real-tmp-root (str (fs/real-path tmp-root))
        scrub-roots [tmp-root real-tmp-root]
        tier (get spec "tier")
        observed-at (now-iso-seconds)
        canary-target (or (first (filter #(string/starts-with? % (str "harnesses/" harness "/"))
                                         (get spec "canary_targets")))
                          (first (get spec "canary_targets")))
        probe-spec (get-in spec ["probes" harness])]
    (try
      (let [binary (resolve-binary harness (:bins opts))]
        (cond
          (nil? binary)
          (let [reasons [{"audience" "maintainer" "text" (str "binary not found for " harness)}]
                entry (build-ledger-entry {:harness harness :ver "0.0.0" :tier tier
                                           :canary-target canary-target :observed-at observed-at
                                           :outcome "inconclusive" :artifact-hashes {}
                                           :reasons reasons :spec spec})]
            (println (str "  [inconclusive] " slug " | " harness " (binary not found)"))
            {:outcome "inconclusive" :entry entry})

          (nil? probe-spec)
          (let [ver (or (detect-version-isolated! harness binary tmp-root) "0.0.0")
                reasons [{"audience" "maintainer" "text" (str "missing probe definition for " harness)}]
                entry (build-ledger-entry {:harness harness :ver ver :tier tier
                                           :canary-target canary-target :observed-at observed-at
                                           :outcome "inconclusive" :artifact-hashes {}
                                           :reasons reasons :spec spec})]
            (println (str "  [inconclusive] " slug " | " harness " (" ver ") missing probe"))
            {:outcome "inconclusive" :entry entry})

          (and (= tier "single_turn_llm") (not (:allow-llm? opts)))
          (let [ver (or (detect-version-isolated! harness binary tmp-root) "0.0.0")
                reasons [{"audience" "maintainer" "text" "requires --allow-llm"}]
                entry (build-ledger-entry {:harness harness :ver ver :tier tier
                                           :canary-target canary-target :observed-at observed-at
                                           :outcome "inconclusive" :artifact-hashes {}
                                           :reasons reasons :spec spec})]
            (println (str "  [inconclusive] " slug " | " harness " (" ver ") requires --allow-llm"))
            {:outcome "inconclusive" :entry entry})

          (:dry-run? opts)
          (let [ver (or (detect-version-isolated! harness binary tmp-root) "0.0.0")
                cmd (build-probe-command harness binary probe-spec
                                         {"$WORK_DIR" "$WORK_DIR" "$TMP_ROOT" "$TMP_ROOT" "$HOME" "$HOME"})]
            (println (str "  [dry-run] " slug " | " harness " (" ver ") -> " (string/join " " cmd)))
            {:outcome "confirmed" :dry-run? true})

          :else
          (let [{:keys [work-dir staged-paths]} (stage-clean-room! root tmp-root harness spec)
                ver (or (detect-version-isolated! harness binary tmp-root) "0.0.0")
                env (build-clean-env (into {} (System/getenv)) tmp-root harness)
                vars {"$WORK_DIR" work-dir
                      "$TMP_ROOT" tmp-root
                      "$HOME" (get env "HOME")}
                cmd (build-probe-command harness binary probe-spec vars)
                artifact (get probe-spec "artifact" "stdout")
                capture-format (get probe-spec "capture_format" "text")
                timeout-ms (get probe-spec "timeout_ms" 15000)
                {:keys [pane stdout stderr timed-out? exit-code]}
                (run-in-isolated-tmux! tmp-root work-dir env cmd timeout-ms)
                raw-output (if (not (string/blank? stdout)) stdout (if (not (string/blank? stderr)) stderr pane))
                scrubbed-output (ledger/scrub-text raw-output scrub-roots)
                parsed-json (when (= capture-format "json")
                              (try (json/parse-string scrubbed-output)
                                   (catch Exception _ nil)))
                staged-files (load-staged-file-observations work-dir staged-paths)
                artifact-file (cond-> {:exists? (not (string/blank? scrubbed-output))}
                                (some? parsed-json) (assoc :data parsed-json))
                observations {:files (assoc staged-files artifact artifact-file)
                              :panes {artifact scrubbed-output
                                      "pane" (ledger/scrub-text pane scrub-roots)}
                              :exit-codes {artifact exit-code
                                           "probe" exit-code}}
                eval-res (cond
                           timed-out?
                           {:outcome "inconclusive"
                            :reasons [{"audience" "maintainer" "text" "tmux probe timed out"}]}

                           (and (= capture-format "json") (nil? parsed-json))
                           {:outcome "inconclusive"
                            :reasons [{"audience" "maintainer"
                                       "text" (str "failed to parse JSON artifact " artifact)}]}

                           :else
                           (ledger/evaluate-experiment spec harness ver observations))
                entry (build-ledger-entry
                       {:harness harness :ver ver :tier tier
                        :canary-target canary-target :observed-at observed-at
                        :outcome (:outcome eval-res)
                        :artifact-hashes {artifact (ledger/sha256-utf8 scrubbed-output)}
                        :reasons (:reasons eval-res)
                        :spec spec})]
            (when (:update-ledger? opts)
              (persist-ledger! path slug spec entry))
            (println (str "  [" (:outcome eval-res) "] " slug " | " harness " (" ver ")"
                          (when-let [rs (seq (:reasons eval-res))]
                            (str " — " (string/join "; " (map #(get % "text") rs))))))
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
