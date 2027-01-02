(ns cli
  "Clean-room tmux-driven experiment runner for agent-harness-specs.
  Pure planning and launch tables live above; thin subprocess and filesystem I/O live below."
  (:require
   [babashka.cli :as bb-cli]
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
    :version-args ["--version"]
    :seed-agy-onboarding? true}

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

(def ^:private llm-credential-profiles
  "Data-driven opt-in credential forwarding rules used ONLY when `--allow-llm` is passed.
  Source files under `$REAL_HOME` are strictly read-only inputs copied into `$TMP_ROOT` with mode 0400."
  {"antigravity-cli"
   {:env-keys []
    :copy-files [{:src-rel ".gemini/antigravity-cli/antigravity-oauth-token"
                  :dest-rel "home/.gemini/antigravity-cli/antigravity-oauth-token"}]
    :seed-json-if-absent [{:dest-rel "home/.gemini/antigravity-cli/settings.json"
                           :content "{}\n"}]}

   "claude-code"
   {:env-keys ["ANTHROPIC_API_KEY"]
    :copy-files []
    :seed-json-if-absent []}

   "codex"
   {:env-keys ["OPENAI_API_KEY"]
    :copy-files [{:src-rel ".codex/auth.json"
                  :dest-rel "codex/auth.json"}]
    :seed-json-if-absent []}

   "grok-build"
   {:env-keys ["XAI_API_KEY"]
    :copy-files []
    :seed-json-if-absent []}

   "opencode"
   {:env-keys ["ANTHROPIC_API_KEY" "OPENAI_API_KEY"]
    :copy-files [{:src-rel ".local/share/opencode/auth.json"
                  :dest-rel "data/opencode/auth.json"}]
    :seed-json-if-absent []}})

(defn plan-llm-credentials
  "Pure clean-room credential forwarding planner.
  Returns empty plans whenever `allow-llm?` is false; never writes to `real-home`."
  [harness real-home host-env tmp-root allow-llm?]
  (if-not allow-llm?
    {:env {} :copy-files [] :seed-files []}
    (let [spec (get llm-credential-profiles harness)
          forwarded-env (into {}
                              (keep (fn [k]
                                      (when-let [v (get host-env k)]
                                        [k v])))
                              (:env-keys spec))
          copies (if (string/blank? real-home)
                   []
                   (mapv (fn [{:keys [src-rel dest-rel]}]
                           {:src (str real-home "/" src-rel)
                            :dest (str tmp-root "/" dest-rel)
                            :mode :readonly})
                         (:copy-files spec)))
          seeds (mapv (fn [{:keys [dest-rel content]}]
                        {:dest (str tmp-root "/" dest-rel)
                         :content content})
                      (:seed-json-if-absent spec))]
      {:env forwarded-env
       :copy-files copies
       :seed-files seeds})))

(defn plan-workspace-vars
  "Pure placeholder map for clean-room path, argument, and environment expansion."
  ([tmp-root env]
   (plan-workspace-vars tmp-root env nil nil))
  ([tmp-root env hook-log-spec]
   (plan-workspace-vars tmp-root env hook-log-spec nil))
  ([tmp-root env hook-log-spec real-tmp-root]
   (let [real-root (or real-tmp-root tmp-root)
         base {"$WORK_DIR" (str tmp-root "/work")
               "$REAL_WORK_DIR" (str real-root "/work")
               "$TMP_ROOT" (str tmp-root)
               "$REAL_TMP_ROOT" (str real-root)
               "$HOME" (get env "HOME")
               "$REAL_HOME" (str real-root "/home")
               "$XDG_CONFIG_HOME" (get env "XDG_CONFIG_HOME")
               "$XDG_DATA_HOME" (get env "XDG_DATA_HOME")
               "$XDG_STATE_HOME" (get env "XDG_STATE_HOME")
               "$CODEX_HOME" (get env "CODEX_HOME")
               "$GROK_HOME" (get env "GROK_HOME")}
         hook-log-path (cond
                         (true? hook-log-spec) (str tmp-root "/hook-events.jsonl")
                         (string? hook-log-spec) (ledger/resolve-workspace-path hook-log-spec base)
                         :else nil)]
     (cond-> base
       hook-log-path (assoc "$HOOK_LOG_FILE" hook-log-path)))))

(defn build-clean-env
  "Pure clean-room `env -i` allowlist builder.
  Explicitly omits `TMUX`, `TMUX_PANE`, `CLAUDECODE`, `CLAUDE_CODE_*`, `ANTHROPIC_*`,
  `OTEL_*`, `AGY_*`, `OPENCODE_*`, `GROK_*`, and `XAI_*` from the parent environment."
  ([host-env tmp-root harness]
   (build-clean-env host-env tmp-root harness nil))
  ([host-env tmp-root harness {:keys [extra-env hook-log-file llm-env preserve-tmpdir? system-tmpdir]}]
   (let [profile (get harness-profiles harness)
         kept (into {}
                    (keep (fn [k]
                            (when-let [v (get host-env k)]
                              [k v])))
                    env-allowlist)
         resolved-host-tmp (or (when-not (string/blank? (get host-env "TMPDIR"))
                                 (get host-env "TMPDIR"))
                               (when-not (string/blank? system-tmpdir)
                                 system-tmpdir))
         tmpdir (if (and preserve-tmpdir? resolved-host-tmp)
                  resolved-host-tmp
                  (str tmp-root "/tmp"))
         isolated {"HOME" (str tmp-root "/home")
                   "XDG_CONFIG_HOME" (str tmp-root "/config")
                   "XDG_DATA_HOME" (str tmp-root "/data")
                   "XDG_CACHE_HOME" (str tmp-root "/cache")
                   "XDG_STATE_HOME" (str tmp-root "/state")
                   "CODEX_HOME" (str tmp-root "/codex")
                   "GROK_HOME" (str tmp-root "/grok")
                   "TMPDIR" tmpdir
                   "TERM" (or (get kept "TERM") "xterm-256color")
                   "LANG" (or (get kept "LANG") "en_US.UTF-8")}]
     (cond-> (merge kept isolated (:extra-env profile) llm-env extra-env)
       hook-log-file (assoc "HOOK_LOG_FILE" hook-log-file)))))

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

(defn assemble-observations
  "Pure observation map builder wiring captured files, glob captures, pane snapshots,
  stdout/stderr/pane text, exit codes, sqlite rows, and optional `hook_log` events,
  text, and parsed JSONL."
  [{:keys [artifact artifact-file captured-files glob-obs file-panes
           scrubbed-snapshots scrubbed-output scrubbed-stdout scrubbed-stderr
           scrubbed-pane exit-code sqlite-obs hook-capture]}]
  (let [base-files (merge captured-files (:files glob-obs) {artifact artifact-file})
        base-panes (merge file-panes
                          (:panes glob-obs)
                          scrubbed-snapshots
                          {artifact scrubbed-output
                           "stdout" scrubbed-stdout
                           "stderr" scrubbed-stderr
                           "pane" scrubbed-pane})]
    (cond-> {:files base-files
             :panes base-panes
             :exit-codes {artifact exit-code
                          "probe" exit-code}
             :sqlite sqlite-obs}
      (some? hook-capture)
      (-> (assoc :hooks (:events hook-capture))
          (assoc-in [:panes "hook_log"] (:scrubbed hook-capture))
          (assoc-in [:files "hook_log"] {:exists? (not (string/blank? (:scrubbed hook-capture)))
                                         :text (:scrubbed hook-capture)
                                         :data (:events hook-capture)})))))

(defn- normalize-fixture-entry
  [entry vars]
  (if (string? entry)
    (let [parts (string/split entry #"/")
          rel-dest (if (> (count parts) 1)
                     (string/join "/" (rest parts))
                     entry)]
      {:src entry
       :dest (str (get vars "$WORK_DIR") "/" rel-dest)
       :obs-key rel-dest
       :executable? false
       :template? false})
    (let [raw-dest (get entry "dest")]
      {:src (get entry "src")
       :dest (ledger/resolve-workspace-path raw-dest vars)
       :obs-key raw-dest
       :executable? (boolean (get entry "executable"))
       :template? (boolean (get entry "template"))})))

(defn plan-staging
  "Pure workspace staging planner merging spec-level and probe-level fixtures, symlinks,
  read-only paths, git initialization, and working directory."
  [spec probe-spec vars]
  (let [raw-fixtures (concat (get spec "fixtures") (get probe-spec "fixtures"))
        raw-symlinks (concat (get spec "symlinks") (get probe-spec "symlinks"))
        raw-readonly (concat (get spec "readonly_paths") (get probe-spec "readonly_paths"))]
    {:fixtures (mapv #(normalize-fixture-entry % vars) raw-fixtures)
     :symlinks (mapv (fn [s]
                       {:link (ledger/resolve-workspace-path (get s "link") vars)
                        :target (ledger/resolve-symlink-target (get s "target") vars)})
                     raw-symlinks)
     :readonly-paths (vec (distinct (map #(ledger/resolve-workspace-path % vars) raw-readonly)))
     :git-init? (boolean (or (true? (get spec "git_init"))
                             (true? (get probe-spec "git_init"))))
     :cwd (if-let [c (get probe-spec "cwd")]
            (ledger/resolve-workspace-path c vars)
            (get vars "$WORK_DIR"))}))

(def ^:private cli-spec
  {:dry-run {:coerce :boolean :default false}
   :allow-llm {:coerce :boolean :default false}
   :update-ledger {:coerce :boolean :default false}
   :domain {:coerce [:string] :default []}
   :harness {:coerce [:string] :default []}
   :experiment {:coerce [:string] :default []}
   :root {:coerce :string :default "."}
   :bin {:coerce [:string] :default []}})

(defn parse-cli-args
  "Pure CLI flag parser."
  [args]
  (let [parsed (bb-cli/parse-opts args
                                  {:spec cli-spec
                                   :restrict true
                                   :error-fn (fn [{:keys [flag msg] :as data}]
                                               (throw (ex-info (or msg (str "Unknown flag: " flag))
                                                               (assoc data :flag flag))))})]
    {:dry-run? (boolean (:dry-run parsed))
     :allow-llm? (boolean (:allow-llm parsed))
     :update-ledger? (boolean (:update-ledger parsed))
     :domains (set (:domain parsed))
     :harnesses (set (:harness parsed))
     :experiments (set (:experiment parsed))
     :bins (into {}
                 (map (fn [entry]
                        (string/split (str entry) #"=" 2)))
                 (:bin parsed))
     :root (:root parsed)}))

(defn filter-specs
  "Pure experiment filter over discovered `{:slug :spec}` entries by `:domains` and `:experiments`."
  [entries {:keys [domains experiments]}]
  (->> entries
       (filter (fn [{:keys [slug spec]}]
                 (and (or (empty? domains) (contains? domains (get spec "domain")))
                      (or (empty? experiments) (contains? experiments slug)))))
       vec))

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
  (doseq [sub ["home" "config" "data" "cache" "state" "codex" "grok" "tmp"]]
    (fs/create-dirs (fs/path tmp-root sub)))
  (let [env (build-clean-env (into {} (System/getenv)) tmp-root harness)
        args (get-in harness-profiles [harness :version-args])
        {:keys [exit out err]} (apply proc/shell {:env env :out :string :err :string :continue true}
                                      binary args)]
    (when (zero? exit)
      (ledger/normalize-version (str out "\n" err)))))

(defn- stage-llm-credentials!
  [cred-plan]
  (doseq [{:keys [src dest]} (:copy-files cred-plan)
          :when (fs/regular-file? src)]
    (fs/create-dirs (fs/parent dest))
    (fs/copy src dest {:replace-existing true})
    (proc/shell {:out :string :err :string :continue true} "chmod" "0400" dest))
  (doseq [{:keys [dest content]} (:seed-files cred-plan)
          :when (not (fs/exists? dest))]
    (fs/create-dirs (fs/parent dest))
    (spit dest content)))

(defn- stage-clean-room!
  [root tmp-root harness env spec probe-spec vars cred-plan]
  (doseq [sub ["home" "config" "data" "cache" "state" "codex" "grok" "tmp" "work"]]
    (fs/create-dirs (fs/path tmp-root sub)))
  (when (get-in harness-profiles [harness :seed-claude-onboarding?])
    (let [onboarding (fs/path root "experiments" "fixtures" "claude-onboarding.json")]
      (when (fs/regular-file? onboarding)
        (fs/copy onboarding (fs/path tmp-root "home" ".claude.json") {:replace-existing true}))))
  (when (get-in harness-profiles [harness :seed-agy-onboarding?])
    (let [onboarding (fs/path root "experiments" "fixtures" "agy-onboarding.json")
          dest (fs/path tmp-root "home" ".gemini" "antigravity-cli" "cache" "onboarding.json")]
      (when (fs/regular-file? onboarding)
        (fs/create-dirs (fs/parent dest))
        (fs/copy onboarding dest {:replace-existing true}))))
  (stage-llm-credentials! cred-plan)
  (let [{:keys [fixtures symlinks readonly-paths git-init? cwd]} (plan-staging spec probe-spec vars)]
    (doseq [{:keys [src dest executable? template?]} fixtures
            :let [src-path (fs/path root "experiments" "fixtures" src)]]
      (when-not (fs/regular-file? src-path)
        (throw (ex-info (str "Missing fixture file: " src-path) {:src src})))
      (fs/create-dirs (fs/parent dest))
      (if template?
        (spit dest (ledger/expand-template (slurp (str src-path)) vars))
        (fs/copy src-path dest {:replace-existing true}))
      (when (or executable? (fs/executable? src-path))
        (proc/shell {:out :string :err :string :continue true} "chmod" "+x" dest)))
    (doseq [{:keys [link target]} symlinks]
      (fs/create-dirs (fs/parent link))
      (when (fs/exists? link {:nofollow-links true})
        (fs/delete-tree link))
      (fs/create-sym-link link target))
    (when git-init?
      (let [{:keys [exit err]} (proc/shell {:dir (get vars "$WORK_DIR")
                                            :env env
                                            :out :string :err :string :continue true}
                                           "git" "init" "-q")]
        (when-not (zero? exit)
          (throw (ex-info (str "git init failed: " err) {:exit exit})))))
    (fs/create-dirs cwd)
    (doseq [ro readonly-paths]
      (when (fs/exists? ro {:nofollow-links true})
        (let [{:keys [exit err]} (proc/shell {:out :string :err :string :continue true}
                                             "chmod" "-R" "a-w" ro)]
          (when-not (zero? exit)
            (throw (ex-info (str "chmod -R a-w failed for " ro ": " err) {:path ro}))))))
    {:work-dir (get vars "$WORK_DIR")
     :cwd cwd
     :staged-fixtures fixtures}))

(defn- shell-quote
  [s]
  (str "'" (string/replace (str s) "'" "'\\''") "'"))

(defn resolve-glob-matches
  "Resolves a workspace path or glob pattern (including hidden segments such as `.system_generated`)
  to sorted regular-file paths."
  [raw-pattern vars]
  (let [expanded (ledger/resolve-workspace-path raw-pattern vars)]
    (if (string/includes? expanded "*")
      (let [[base rel] (ledger/split-glob-pattern expanded)]
        (if (fs/directory? base)
          (->> (fs/glob base rel {:hidden true})
               (filter fs/regular-file?)
               (map str)
               sort
               vec)
          []))
      (if (fs/regular-file? expanded) [expanded] []))))

(defn- execute-tmux-steps!
  [sock env steps vars]
  (loop [remaining steps
         snapshots {}]
    (if (empty? remaining)
      {:ok? true :snapshots snapshots}
      (let [step (first remaining)
            action (get step "action")]
        (case action
          "sleep_ms"
          (do (Thread/sleep (long (get step "ms")))
              (recur (rest remaining) snapshots))

          "send_keys"
          (let [keys-vec (ledger/expand-probe-args (get step "keys") vars)
                cmd (cond-> ["tmux" "-L" sock "send-keys"]
                      (true? (get step "literal")) (conj "-l")
                      true (into keys-vec))]
            (apply proc/shell {:env env :out :string :err :string :continue true} cmd)
            (recur (rest remaining) snapshots))

          "snapshot_pane"
          (let [{:keys [out]} (proc/shell {:env env :out :string :err :string :continue true}
                                          "tmux" "-L" sock "capture-pane" "-p" "-J" "-S" "-")]
            (recur (rest remaining) (assoc snapshots (get step "name") (or out ""))))

          "wait_file"
          (let [raw-path (get step "path")
                contains-re (some-> (get step "contains") re-pattern)
                deadline (+ (System/currentTimeMillis) (long (get step "timeout_ms" 10000)))
                matched?
                (loop []
                  (let [matches (resolve-glob-matches raw-path vars)]
                    (cond
                      (some (fn [p]
                              (and (fs/regular-file? p)
                                   (or (nil? contains-re)
                                       (boolean (re-find contains-re (slurp p))))))
                            matches)
                      true

                      (>= (System/currentTimeMillis) deadline)
                      false

                      :else
                      (do (Thread/sleep 100) (recur)))))]
            (if matched?
              (recur (rest remaining) snapshots)
              {:ok? false :snapshots snapshots
               :reason (str "tmux wait_file timed out for " raw-path)}))

          "wait_pane"
          (let [pat (re-pattern (str (get step "regex")))
                deadline (+ (System/currentTimeMillis) (long (get step "timeout_ms" 10000)))
                matched?
                (loop []
                  (let [{:keys [out]} (proc/shell {:env env :out :string :err :string :continue true}
                                                  "tmux" "-L" sock "capture-pane" "-p" "-J" "-S" "-")]
                    (cond
                      (and out (re-find pat out)) true
                      (>= (System/currentTimeMillis) deadline) false
                      :else (do (Thread/sleep 100) (recur)))))]
            (if matched?
              (recur (rest remaining) snapshots)
              {:ok? false :snapshots snapshots
               :reason (str "tmux wait_pane timed out waiting for /" (get step "regex") "/")}))

          {:ok? false :snapshots snapshots
           :reason (str "unknown tmux step action: " action)})))))

(defn- run-in-isolated-tmux!
  [tmp-root cwd env cmd-vec timeout-ms tmux-steps terminate-after-steps? vars]
  (let [sock (str "agent-harness-exp-" (.pid (java.lang.ProcessHandle/current)) "-" (rand-int 100000))
        out-file (str (fs/path tmp-root "probe.out"))
        err-file (str (fs/path tmp-root "probe.err"))
        done-file (str (fs/path tmp-root "done.rc"))
        escaped (string/join " " (map shell-quote cmd-vec))
        interactive? (boolean (seq tmux-steps))
        shell-cmd (if interactive?
                    (str escaped "; rc=$?; printf '%s' \"$rc\" > " (shell-quote done-file))
                    (str escaped
                         " > " (shell-quote out-file)
                         " 2> " (shell-quote err-file)
                         "; rc=$?; cat " (shell-quote out-file) " " (shell-quote err-file)
                         "; printf '%s' \"$rc\" > " (shell-quote done-file)))]
    (try
      (proc/shell {:env env :out :string :err :string :continue true}
                  "tmux" "-L" sock "-f" "/dev/null"
                  "new-session" "-d" "-x" "120" "-y" "40" "-c" cwd
                  "sh" "-c" shell-cmd)
      (let [step-res (if interactive?
                       (execute-tmux-steps! sock env tmux-steps vars)
                       {:ok? true :snapshots {}})
            snapshots (or (:snapshots step-res) {})
            deadline (+ (System/currentTimeMillis) timeout-ms)]
        (cond
          (not (:ok? step-res))
          (let [{:keys [out]} (proc/shell {:env env :out :string :err :string :continue true}
                                          "tmux" "-L" sock "capture-pane" "-p" "-J" "-S" "-")]
            {:pane (or out "")
             :snapshots snapshots
             :stdout ""
             :stderr ""
             :timed-out? true
             :timeout-reason (:reason step-res)
             :exit-code nil})

          (and interactive? terminate-after-steps?)
          (let [{:keys [out]} (proc/shell {:env env :out :string :err :string :continue true}
                                          "tmux" "-L" sock "capture-pane" "-p" "-J" "-S" "-")]
            {:pane (or out "")
             :snapshots snapshots
             :stdout ""
             :stderr ""
             :timed-out? false
             :exit-code (if (fs/regular-file? done-file)
                          (parse-long (string/trim (slurp done-file)))
                          0)})

          :else
          (loop []
            (if (or (fs/regular-file? done-file) (>= (System/currentTimeMillis) deadline))
              (let [{:keys [out]} (proc/shell {:env env :out :string :err :string :continue true}
                                              "tmux" "-L" sock "capture-pane" "-p" "-J" "-S" "-")]
                {:pane (or out "")
                 :snapshots snapshots
                 :stdout (if (fs/regular-file? out-file) (slurp out-file) "")
                 :stderr (if (fs/regular-file? err-file) (slurp err-file) "")
                 :timed-out? (not (fs/regular-file? done-file))
                 :exit-code (when (fs/regular-file? done-file)
                              (parse-long (string/trim (slurp done-file))))})
              (do (Thread/sleep 50) (recur))))))
      (finally
        (proc/shell {:env env :out :string :err :string :continue true}
                    "tmux" "-L" sock "kill-server")))))

(defn- read-observed-file!
  [abs-path scrub-roots]
  (let [exists? (fs/exists? abs-path)]
    (if-not (and exists? (fs/regular-file? abs-path))
      {:exists? exists?}
      (let [lower (string/lower-case (str abs-path))
            scrubbed (ledger/scrub-text (slurp (str abs-path)) scrub-roots)
            parsed (cond
                     (string/ends-with? lower ".json")
                     (try (json/parse-string scrubbed) (catch Exception _ nil))

                     (string/ends-with? lower ".jsonl")
                     (ledger/parse-jsonl scrubbed)

                     (or (string/ends-with? lower ".yaml") (string/ends-with? lower ".yml"))
                     (try (parse-yaml-1-2! abs-path) (catch Exception _ nil))

                     :else scrubbed)]
        (cond-> {:exists? true :text scrubbed}
          (some? parsed) (assoc :data parsed))))))

(defn- capture-file-observations!
  [staged-fixtures read-files vars scrub-roots]
  (let [staged-map
        (into {}
              (map (fn [{:keys [dest obs-key]}]
                     [obs-key (read-observed-file! dest scrub-roots)]))
              staged-fixtures)
        explicit-map
        (into {}
              (map (fn [raw-path]
                     [raw-path (read-observed-file! (ledger/resolve-workspace-path raw-path vars) scrub-roots)]))
              read-files)]
    (merge staged-map explicit-map)))

(defn- capture-glob-observations!
  [read-globs vars scrub-roots]
  (reduce-kv
   (fn [acc alias raw-glob]
     (let [matches (resolve-glob-matches raw-glob vars)
           obs-list (mapv #(read-observed-file! % scrub-roots) matches)
           rel-paths (mapv #(ledger/scrub-text % scrub-roots) matches)]
       (if (empty? matches)
         (-> acc
             (assoc-in [:files alias] {:exists? false})
             (assoc-in [:files (str alias "_matches")] {:exists? true :data []}))
         (let [joined-text (string/join "\n" (keep :text obs-list))
               combined-data (if (= 1 (count obs-list))
                               (:data (first obs-list))
                               (if (every? #(sequential? (:data %)) obs-list)
                                 (vec (mapcat :data obs-list))
                                 (mapv :data obs-list)))]
           (-> acc
               (assoc-in [:files alias] (cond-> {:exists? true :text joined-text}
                                          (some? combined-data) (assoc :data combined-data)))
               (assoc-in [:files (str alias "_matches")] {:exists? true :data rel-paths})
               (assoc-in [:panes alias] joined-text))))))
   {:files {} :panes {}}
   read-globs))

(defn- capture-hook-log!
  [vars scrub-roots]
  (when-let [hook-path (get vars "$HOOK_LOG_FILE")]
    (if (fs/regular-file? hook-path)
      (let [scrubbed (ledger/scrub-text (slurp hook-path) scrub-roots)]
        {:events (ledger/parse-jsonl scrubbed)
         :scrubbed scrubbed})
      {:events [] :scrubbed ""})))

(defn- capture-sqlite-observations!
  [sqlite-queries vars]
  (into {}
        (keep (fn [[qid qspec]]
                (let [db-path (first (resolve-glob-matches (get qspec "db") vars))
                      sql (get qspec "sql")]
                  (when (and db-path (fs/regular-file? db-path))
                    (let [{:keys [exit out]} (proc/shell {:out :string :err :string :continue true}
                                                         "sqlite3" "-json" db-path sql)]
                      (when (zero? exit)
                        [qid (ledger/parse-sqlite-json out)]))))))
        sqlite-queries))

(defn- run-pre-commands!
  [binary pre-commands cwd env vars scrub-roots]
  (loop [remaining pre-commands]
    (if (empty? remaining)
      {:ok? true}
      (let [cmd-args (ledger/expand-probe-args (first remaining) vars)
            {:keys [exit out err]} (apply proc/shell {:dir cwd :env env :out :string :err :string :continue true}
                                          binary cmd-args)]
        (if (zero? exit)
          (recur (rest remaining))
          {:ok? false
           :reason (str "pre_command failed (exit " exit "): "
                        (string/trim (ledger/scrub-text (if (not (string/blank? err)) err out) scrub-roots)))})))))

(defn- discover-specs
  [root opts]
  (->> (fs/glob root "experiments/*/*/spec.yaml")
       (filter fs/regular-file?)
       sort
       (map (fn [p]
              (let [spec (parse-yaml-1-2! p)
                    slug (str (get spec "domain") "/" (get spec "id"))]
                {:path p :slug slug :spec spec})))
       (#(filter-specs % opts))))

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

(defn- detect-system-tmpdir!
  []
  (let [{:keys [exit out]} (proc/shell {:out :string :err :string :continue true}
                                       "getconf" "DARWIN_USER_TEMP_DIR")
        trimmed (string/trim (or out ""))]
    (when (and (zero? exit) (not (string/blank? trimmed)))
      trimmed)))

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
        probe-spec (get-in spec ["probes" harness])
        host-env (into {} (System/getenv))]
    (try
      (let [binary (resolve-binary harness (:bins opts))]
        (cond
          (nil? binary)
          (do
            (println (str "  [inconclusive] " slug " | " harness " (binary not found; skipped ledger write)"))
            {:outcome "inconclusive" :executed? false :binary-found? false})

          (nil? probe-spec)
          (let [ver (or (detect-version-isolated! harness binary tmp-root) "0.0.0")]
            (println (str "  [inconclusive] " slug " | " harness " (" ver ") missing probe"))
            {:outcome "inconclusive" :executed? false :binary-found? true})

          (and (= tier "single_turn_llm") (not (:allow-llm? opts)))
          (let [ver (or (detect-version-isolated! harness binary tmp-root) "0.0.0")]
            (println (str "  [inconclusive] " slug " | " harness " (" ver ") requires --allow-llm"))
            {:outcome "inconclusive" :executed? false :binary-found? true})

          (:dry-run? opts)
          (let [ver (or (detect-version-isolated! harness binary tmp-root) "0.0.0")
                cmd (build-probe-command harness binary probe-spec
                                         {"$WORK_DIR" "$WORK_DIR" "$TMP_ROOT" "$TMP_ROOT"
                                          "$HOME" "$HOME" "$CODEX_HOME" "$CODEX_HOME"
                                          "$XDG_CONFIG_HOME" "$XDG_CONFIG_HOME"
                                          "$HOOK_LOG_FILE" "$HOOK_LOG_FILE"})]
            (println (str "  [dry-run] " slug " | " harness " (" ver ") -> " (string/join " " cmd)))
            {:outcome "confirmed" :dry-run? true :executed? false :binary-found? true})

          :else
          (let [preserve-tmpdir? (true? (get probe-spec "preserve_tmpdir"))
                system-tmpdir (when preserve-tmpdir? (detect-system-tmpdir!))
                base-env (build-clean-env host-env tmp-root harness
                                          {:preserve-tmpdir? preserve-tmpdir?
                                           :system-tmpdir system-tmpdir})
                vars (plan-workspace-vars tmp-root base-env (get probe-spec "hook_log") real-tmp-root)
                cred-plan (plan-llm-credentials harness (get host-env "HOME") host-env tmp-root (:allow-llm? opts))
                extra-env (ledger/expand-env-map (get probe-spec "env") vars)
                env (build-clean-env host-env tmp-root harness
                                     {:extra-env extra-env
                                      :hook-log-file (get vars "$HOOK_LOG_FILE")
                                      :llm-env (:env cred-plan)
                                      :preserve-tmpdir? preserve-tmpdir?
                                      :system-tmpdir system-tmpdir})
                {:keys [cwd staged-fixtures]} (stage-clean-room! root tmp-root harness env spec probe-spec vars cred-plan)
                ver (or (detect-version-isolated! harness binary tmp-root) "0.0.0")
                pre-res (run-pre-commands! binary (get probe-spec "pre_commands") cwd env vars scrub-roots)
                artifact (get probe-spec "artifact" "stdout")
                capture-format (get probe-spec "capture_format" "text")
                timeout-ms (get probe-spec "timeout_ms" 15000)
                tmux-steps (get probe-spec "tmux_steps")
                terminate-after-steps? (true? (get probe-spec "terminate_after_steps"))]
            (if-not (:ok? pre-res)
              (let [reasons [{"audience" "maintainer" "text" (:reason pre-res)}]
                    entry (build-ledger-entry
                           {:harness harness :ver ver :tier tier
                            :canary-target canary-target :observed-at observed-at
                            :outcome "inconclusive" :artifact-hashes {}
                            :reasons reasons :spec spec})]
                (when (ledger/should-persist-ledger? {:update-ledger? (:update-ledger? opts)
                                                      :dry-run? (:dry-run? opts)
                                                      :executed? true
                                                      :binary-found? true})
                  (persist-ledger! path slug spec entry))
                (println (str "  [inconclusive] " slug " | " harness " (" ver ") — " (:reason pre-res)))
                {:outcome "inconclusive" :entry entry})
              (let [cmd (build-probe-command harness binary probe-spec vars)
                    {:keys [pane snapshots stdout stderr timed-out? timeout-reason exit-code]}
                    (run-in-isolated-tmux! tmp-root cwd env cmd timeout-ms tmux-steps terminate-after-steps? vars)
                    raw-output (if (not (string/blank? stdout))
                                 stdout
                                 (if (not (string/blank? stderr)) stderr pane))
                    scrubbed-output (ledger/scrub-text raw-output scrub-roots)
                    scrubbed-stdout (ledger/scrub-text stdout scrub-roots)
                    scrubbed-stderr (ledger/scrub-text stderr scrub-roots)
                    scrubbed-pane (ledger/scrub-text pane scrub-roots)
                    scrubbed-snapshots (into {}
                                             (map (fn [[k v]] [k (ledger/scrub-text v scrub-roots)]))
                                             snapshots)
                    parsed-json (when (= capture-format "json")
                                  (try (json/parse-string scrubbed-output)
                                       (catch Exception _ nil)))
                    captured-files (capture-file-observations! staged-fixtures (get probe-spec "read_files") vars scrub-roots)
                    glob-obs (capture-glob-observations! (get probe-spec "read_globs") vars scrub-roots)
                    hook-capture (capture-hook-log! vars scrub-roots)
                    sqlite-obs (capture-sqlite-observations! (get probe-spec "sqlite_queries") vars)
                    artifact-file (cond-> {:exists? (not (string/blank? scrubbed-output))
                                           :text scrubbed-output}
                                    (some? parsed-json) (assoc :data parsed-json))
                    file-panes (into {}
                                     (keep (fn [[k v]] (when (:text v) [k (:text v)])))
                                     captured-files)
                    observations (assemble-observations
                                  {:artifact artifact
                                   :artifact-file artifact-file
                                   :captured-files captured-files
                                   :glob-obs glob-obs
                                   :file-panes file-panes
                                   :scrubbed-snapshots scrubbed-snapshots
                                   :scrubbed-output scrubbed-output
                                   :scrubbed-stdout scrubbed-stdout
                                   :scrubbed-stderr scrubbed-stderr
                                   :scrubbed-pane scrubbed-pane
                                   :exit-code exit-code
                                   :sqlite-obs sqlite-obs
                                   :hook-capture hook-capture})
                    eval-res (cond
                               timed-out?
                               {:outcome "inconclusive"
                                :reasons [{"audience" "maintainer"
                                           "text" (or timeout-reason "tmux probe timed out")}]}

                               (and (= capture-format "json") (nil? parsed-json))
                               {:outcome "inconclusive"
                                :reasons [{"audience" "maintainer"
                                           "text" (str "failed to parse JSON artifact " artifact)}]}

                               :else
                               (ledger/evaluate-experiment spec harness ver observations))
                    glob-hashes (into {}
                                      (keep (fn [[k txt]]
                                              (when (not (string/blank? txt))
                                                [k (ledger/sha256-utf8 txt)])))
                                      (:panes glob-obs))
                    snap-hashes (into {}
                                      (keep (fn [[k txt]]
                                              (when (not (string/blank? txt))
                                                [k (ledger/sha256-utf8 txt)])))
                                      scrubbed-snapshots)
                    artifact-hashes (cond-> (merge {artifact (ledger/sha256-utf8 scrubbed-output)}
                                                   glob-hashes
                                                   snap-hashes)
                                      (and hook-capture (not (string/blank? (:scrubbed hook-capture))))
                                      (assoc "hook_log" (ledger/sha256-utf8 (:scrubbed hook-capture))))
                    entry (build-ledger-entry
                           {:harness harness :ver ver :tier tier
                            :canary-target canary-target :observed-at observed-at
                            :outcome (:outcome eval-res)
                            :artifact-hashes artifact-hashes
                            :reasons (:reasons eval-res)
                            :spec spec})]
                (when (ledger/should-persist-ledger? {:update-ledger? (:update-ledger? opts)
                                                      :dry-run? (:dry-run? opts)
                                                      :executed? true
                                                      :binary-found? true})
                  (persist-ledger! path slug spec entry))
                (println (str "  [" (:outcome eval-res) "] " slug " | " harness " (" ver ")"
                              (when-let [rs (seq (:reasons eval-res))]
                                (str " — " (string/join "; " (map #(get % "text") rs))))))
                {:outcome (:outcome eval-res) :entry entry})))))
      (finally
        (proc/shell {:out :string :err :string :continue true} "chmod" "-R" "u+w" tmp-root)
        (fs/delete-tree tmp-root)))))

(defn -main
  [& args]
  (let [opts (parse-cli-args args)
        root (str (fs/canonicalize (:root opts)))
        specs (discover-specs root opts)]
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
