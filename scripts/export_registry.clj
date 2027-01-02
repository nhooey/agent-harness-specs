(ns export-registry
  "Pure-core / thin-shell exporter compiling the YAML registry into a single
  deterministic JSON projection (`dist/registry.json`) for IFD-free Nix and
  programmatic consumption."
  (:require
   [babashka.cli :as cli]
   [babashka.fs :as fs]
   [babashka.process :as proc]
   [cheshire.core :as json]
   [clojure.walk :as walk]))

(defn- sort-keys-deep
  [node]
  (walk/postwalk
   (fn [x]
     (if (map? x)
       (into (sorted-map-by (fn [a b] (compare (str a) (str b)))) x)
       x))
   node))

(defn- supported-status?
  [entry]
  (contains? #{"verified" "partial"} (get entry "verification_status")))

(defn- build-side-effect-projections
  [canonical harnesses]
  (let [profiles (get-in canonical ["tools" "side_effect_profiles"])
        canon-tools (get-in canonical ["tools" "tools"])]
    (if (and (map? profiles) (map? canon-tools))
      (into (sorted-map)
            (map (fn [[profile-id profile-def]]
                   (let [tool-classes (->> canon-tools
                                           (filter (fn [[_ t]] (= profile-id (get t "side_effect"))))
                                           (map first)
                                           sort
                                           vec)
                         by-harness
                         (into (sorted-map)
                               (keep (fn [[harness h-docs]]
                                       (when-let [tools-doc (get h-docs "tools")]
                                         (let [h-tools (get tools-doc "tools")
                                               aliases (get tools-doc "hook_tool_aliases")
                                               names (->> tool-classes
                                                          (mapcat (fn [tc]
                                                                    (let [entry (get h-tools tc)]
                                                                      (when (supported-status? entry)
                                                                        (concat
                                                                         (->> (get entry "mappings")
                                                                              (remove #(contains? % "synthetic_predicate"))
                                                                              (map #(get % "native_name")))
                                                                         (get aliases tc))))))
                                                          (filter string?)
                                                          distinct
                                                          sort
                                                          vec)]
                                           [harness names]))))
                               harnesses)]
                     [profile-id
                      {"description" (get profile-def "description")
                       "tool_classes" tool-classes
                       "by_harness" by-harness}])))
            profiles)
      (sorted-map))))

(defn- build-hook-capability-projections
  [canonical harnesses]
  (let [hook-modes (get-in canonical ["lifecycle" "hook_modes"])
        mode-caps (get-in canonical ["lifecycle" "hook_mode_capabilities"])
        mode-aliases (or (get-in canonical ["lifecycle" "hook_mode_aliases"]) {})
        mode-set (set hook-modes)]
    (if (and (seq hook-modes) (map? mode-caps))
      (into (sorted-map)
            (keep (fn [[harness h-docs]]
                    (when-let [life (get h-docs "lifecycle")]
                      (let [ask-fallback (get-in life ["execution_model" "wire_schema" "ask_fallback"])
                            ask-fallback-mode (when ask-fallback
                                                (let [norm (get mode-aliases ask-fallback ask-fallback)]
                                                  (when (contains? mode-set norm) norm)))
                            events-proj
                            (into (sorted-map)
                                  (map (fn [[ev-id ev]]
                                         (let [status (get ev "verification_status")
                                               active? (supported-status? ev)
                                               ev-caps (set (get ev "capabilities"))
                                               ev-enc (or (get ev "decision_encodings") {})
                                               modes
                                               (into (sorted-map)
                                                     (map (fn [m]
                                                            (let [req-caps (vec (get-in mode-caps [m "any_of_capabilities"]))
                                                                  matched (if active?
                                                                            (vec (sort (filter ev-caps req-caps)))
                                                                            [])
                                                                  supported? (if (empty? req-caps)
                                                                               true
                                                                               (and active? (boolean (seq matched))))
                                                                  encs (into (sorted-map)
                                                                             (for [c matched
                                                                                   :when (contains? ev-enc c)]
                                                                               [c (get ev-enc c)]))
                                                                  base {"supported" supported?
                                                                        "matched_capabilities" matched
                                                                        "decision_encodings" encs}
                                                                  entry (if (and (= m "review")
                                                                                 (not supported?)
                                                                                 (= ev-id "tool.before_execute")
                                                                                 ask-fallback-mode)
                                                                          (assoc base "fallback_mode" ask-fallback-mode)
                                                                          base)]
                                                              [m entry])))
                                                     hook-modes)]
                                           [ev-id
                                            {"verification_status" status
                                             "native_name" (get ev "native_name")
                                             "modes" modes}])))
                                  (get life "events"))]
                        [harness events-proj]))))
            harnesses)
      (sorted-map))))

(defn build-registry-doc
  "Pure aggregation of parsed registry documents (`{\"rel/path.yaml\" data}`)
  into a deterministic compiled registry map with top-level `schema_version`,
  `canonical`, `harnesses`, `experiments`, and `projections` keys."
  [docs]
  (let [canonical (reduce-kv
                   (fn [acc rel data]
                     (if-let [[_ name] (re-matches #"^canonical/([^/]+)\.yaml$" rel)]
                       (assoc acc name data)
                       acc))
                   (sorted-map)
                   docs)
        harnesses (reduce-kv
                   (fn [acc rel data]
                     (if-let [[_ harness leaf] (re-matches #"^harnesses/([^/]+)/([^/]+)\.yaml$" rel)]
                       (assoc-in acc [harness leaf] data)
                       acc))
                   (sorted-map)
                   docs)
        experiments (reduce-kv
                     (fn [acc rel data]
                       (if-let [[_ domain id] (re-matches #"^experiments/([^/]+)/([^/]+)/results\.yaml$" rel)]
                         (assoc acc (str domain "/" id) data)
                         acc))
                     (sorted-map)
                     docs)
        projections {"side_effect_profiles" (build-side-effect-projections canonical harnesses)
                     "hook_capabilities" (build-hook-capability-projections canonical harnesses)}]
    (sort-keys-deep
     {"schema_version" 1
      "canonical" canonical
      "harnesses" harnesses
      "experiments" experiments
      "projections" projections})))

(defn render-registry-json
  "Renders a compiled registry document as deterministic pretty-printed JSON with a trailing newline."
  [doc]
  (str (json/generate-string (sort-keys-deep doc) {:pretty true}) "\n"))

(def ^:private cli-spec
  {:root {:coerce :string
          :default "."
          :desc "Repository root directory"}
   :out {:coerce :string
         :desc "Output path for compiled registry JSON"}})

(defn parse-args
  "Pure CLI argument parser supporting `--root <dir>` and `--out <path>`."
  [args]
  (try
    (let [{:keys [root out]} (cli/parse-opts args {:spec cli-spec :restrict true})]
      (cond
        (not (and (string? root) (seq root)))
        {:ok? false :error "Missing value for --root"}

        (not (and (string? out) (seq out)))
        {:ok? false :error "Usage: bb -m export-registry [--root <dir>] --out <path>"}

        :else
        {:ok? true :root root :out out}))
    (catch clojure.lang.ExceptionInfo e
      {:ok? false :error (ex-message e)})))

(defn- glob-rel-files
  [root pattern]
  (->> (fs/glob root pattern)
       (filter fs/regular-file?)
       (map #(str (fs/relativize root %)))
       sort
       vec))

(defn- parse-yaml-1-2!
  [root rel-path]
  (let [{:keys [exit out err]} (proc/shell {:dir root :out :string :err :string :continue true}
                                           "yq" "--output-format=json" "--indent=0" "." rel-path)]
    (when-not (zero? exit)
      (binding [*out* *err*]
        (when (seq err) (print err)))
      (throw (ex-info (str "yq failed for " rel-path " (exit " exit ")") {:path rel-path :exit exit})))
    (json/parse-string out)))

(defn- write-file-atomically!
  [dest content]
  (let [parent (fs/parent dest)
        _ (when parent (fs/create-dirs parent))
        tmp (fs/create-temp-file {:dir (or parent ".") :prefix ".registry-" :suffix ".tmp"})]
    (try
      (spit (str tmp) content)
      (fs/move tmp dest {:replace-existing true :atomic-move true})
      (catch Throwable t
        (fs/delete-if-exists tmp)
        (throw t)))))

(defn export-registry!
  "Reads YAML 1.2 registry files under `root`, compiles them, and atomically writes `out-path`."
  [root out-path]
  (let [files (vec (concat (glob-rel-files root "canonical/*.yaml")
                           (glob-rel-files root "harnesses/*/*.yaml")
                           (glob-rel-files root "experiments/*/*/results.yaml")))
        docs (into (sorted-map)
                   (map (fn [rel] [rel (parse-yaml-1-2! root rel)]))
                   files)
        rendered (render-registry-json (build-registry-doc docs))]
    (write-file-atomically! out-path rendered)
    {:files (count files) :bytes (count (.getBytes rendered "UTF-8"))}))

(defn -main
  [& args]
  (let [{:keys [ok? root out error]} (parse-args args)]
    (if-not ok?
      (do
        (binding [*out* *err*]
          (println error))
        (System/exit 1))
      (let [canon-root (str (fs/canonicalize root))
            {:keys [files bytes]} (export-registry! canon-root out)]
        (println (str "Exported " files " YAML file(s) (" bytes " bytes) to " out))))))

(when (= *file* (System/getProperty "babashka.file"))
  (apply -main *command-line-args*))
