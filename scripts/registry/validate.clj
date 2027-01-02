(ns registry.validate
  "Pure-core / thin-shell offline registry validator for agent-harness-specs."
  (:require
   [babashka.fs :as fs]
   [babashka.process :as proc]
   [cheshire.core :as json]
   [clojure.string :as string]
   [export-schemas :as exporter]
   [registry.refs :as refs]
   [schemas.core :as schemas]))

(defn extract-citations
  "Pure extraction of all claim-level citations from harness leaf documents plus
  provenance `source_id` references from `meta.yaml` (`version_source_ids`) and
  domain `verification.source_ids`, into citena's `{schema_version: 1, citations: [...]}` shape."
  ([harness-leaf-docs]
   (extract-citations harness-leaf-docs []))
  ([harness-leaf-docs harness-meta-docs]
   (letfn [(collect-from [node]
             (cond
               (map? node)
               (concat
                (when (contains? node "citations")
                  (let [cits (get node "citations")]
                    (when (sequential? cits) cits)))
                (mapcat collect-from (vals node)))

               (sequential? node)
               (mapcat collect-from node)

               :else nil))]
     (let [claim-cits (mapcat collect-from harness-leaf-docs)
           provenance-ids (concat
                           (mapcat #(get % "version_source_ids") harness-meta-docs)
                           (mapcat #(get-in % ["verification" "source_ids"]) harness-leaf-docs))
           provenance-cits (map (fn [sid]
                                  {"source_id" sid
                                   "mode" "cite"
                                   "notes" "Harness provenance metadata."})
                                (distinct (filter string? provenance-ids)))]
       {"schema_version" 1
        "citations" (vec (concat claim-cits provenance-cits))}))))

(def ^:private external-schema-files
  "Maps external `citena` validation targets to exported filenames under `CITENA_SCHEMAS`."
  {:external/citena-config "config.schema.json"
   :external/sources "sources.schema.json"
   :external/watch "watch.schema.json"
   :external/watch-lock "watch-lock.schema.json"
   :external/ledger "ledger.schema.json"})

(defn evaluate-citena-report
  "Pure evaluation of `citena verify --public-only --format json` output.
  Requires exit code 0, `passed: true`, `strict: true` (exercising `citena`'s shipped
  `drift.strict: true` default), `drift_skipped: false`, `exit_code: 0`, zero top-level
  errors, zero failures, zero error/warning policy findings, zero unused witnesses, and
  zero drift watch gaps."
  [exit-code report]
  (if-not (map? report)
    {:ok? false
     :reasons [(str "citena verify exited " exit-code " without a JSON report")]}
    (let [has-errors? (boolean (seq (get report "errors")))
          failures (vec (get report "failures"))
          policy-findings (vec (get report "policy_findings"))
          failing-policy (vec (filter #(#{"error" "warning"} (get % "severity")) policy-findings))
          unused (vec (get report "unused_witnesses"))
          watch-gaps (vec (get-in report ["drift" "watch_gaps"]))
          report-exit (get report "exit_code")
          passed? (true? (get report "passed"))
          strict? (true? (get report "strict"))
          drift-skipped? (true? (get report "drift_skipped"))
          reasons (cond-> []
                    (not (zero? exit-code))
                    (conj (str "citena verify exited " exit-code))

                    (and (some? report-exit) (not (zero? report-exit)))
                    (conj (str "citena verify reported exit_code: " report-exit))

                    (not passed?)
                    (conj "citena verify reported passed: false")

                    (not strict?)
                    (conj "citena verify reported strict: false")

                    drift-skipped?
                    (conj "citena verify reported drift_skipped: true")

                    has-errors?
                    (conj "citena verify reported top-level errors")

                    (seq failures)
                    (conj (str "citena verify reported failures: "
                               (string/join ", " failures)))

                    (seq failing-policy)
                    (conj (str "citena verify reported " (count failing-policy) " policy finding(s)"))

                    (seq unused)
                    (conj (str "citena verify reported " (count unused) " unused witness(es)"))

                    (seq watch-gaps)
                    (conj (str "citena verify reported " (count watch-gaps) " watch gap(s)")))
          ledger-count (count (get report "ledgers"))]
      {:ok? (empty? reasons)
       :reasons reasons
       :ledgers ledger-count
       :unused (count unused)
       :policy-findings (count policy-findings)})))

(defn- step!
  [msg]
  (println (str "==> " msg)))

(defn- fail!
  [msg]
  (binding [*out* *err*]
    (println (str "validate-registry: " msg)))
  (System/exit 1))

(defn- run-cmd!
  "Runs a subprocess in `dir` and returns `{:exit :out :err}`, failing fast unless `:allow-fail?`."
  [{:keys [dir in allow-fail?]} & cmd]
  (let [opts (cond-> {:dir dir :out :string :err :string :continue true}
               (some? in) (assoc :in in))
        res (apply proc/shell opts cmd)]
    (when (and (not allow-fail?) (not (zero? (:exit res))))
      (binding [*out* *err*]
        (when (seq (:out res)) (print (:out res)))
        (when (seq (:err res)) (print (:err res)))
        (flush))
      (fail! (str (first cmd) " exited " (:exit res))))
    res))

(defn- glob-rel-files
  [root pattern]
  (->> (fs/glob root pattern)
       (filter fs/regular-file?)
       (map #(str (fs/relativize root %)))
       sort
       vec))

(defn- discover-registry-files
  [root]
  (let [top (vec (for [f ["citena/citena.yaml" "citena/sources.yaml" "citena/watch.yaml" "citena/watch.lock.yaml"]
                       :when (fs/regular-file? (fs/path root f))]
                   f))]
    (vec (concat top
                 (glob-rel-files root "canonical/*.yaml")
                 (glob-rel-files root "harnesses/*/*.yaml")
                 (glob-rel-files root "experiments/*/*/*.yaml")))))

(defn- parse-yaml-1-2!
  "Parses YAML 1.2 strictly via `yq --output-format=json --indent=0` + Cheshire (never SnakeYAML 1.1)."
  [root rel-path]
  (let [{:keys [out]} (run-cmd! {:dir root} "yq" "--output-format=json" "--indent=0" "." rel-path)]
    (json/parse-string out)))

(defn- format-schema-errors
  [rel-path errors]
  (string/join "\n"
               (map (fn [{:keys [path message]}]
                      (str rel-path
                           (when (seq path) (str " at " (string/join "." (map str path))))
                           ": " message))
                    errors)))

(defn- validate-exported-schemas!
  [root work-dir]
  (step! "exporting and checking Draft 2020-12 JSON Schemas (metaschema, zero remote $id)")
  (let [schema-dir (str (fs/path work-dir "schemas"))
        written (exporter/write-schemas! schema-dir)
        abs-paths (mapv #(str (fs/path schema-dir %)) written)]
    (doseq [rel written
            :let [parsed (json/parse-string (slurp (str (fs/path schema-dir rel))))
                  remote (schemas/find-remote-ids parsed)]
            :when (seq remote)]
      (fail! (str "remote $id found in exported schema " rel ": " (pr-str remote))))
    (apply run-cmd! {:dir root} "check-jsonschema" "--quiet" "--check-metaschema" abs-paths)
    (println (str "    " (count written) " exported Draft 2020-12 schema(s) valid"))))

(defn- validate-anchors!
  [root registry-files]
  (step! "anchor, alias, and merge-key guard")
  (let [expr "([.. | select(anchor != \"\" or kind == \"alias\")] | length) + ([.. | key | select(tag == \"!!merge\")] | length)"]
    (doseq [rel registry-files]
      (let [{:keys [out]} (run-cmd! {:dir root} "yq" expr rel)
            cnt (parse-long (string/trim out))]
        (when-not (and cnt (zero? cnt))
          (fail! (str rel ": YAML anchors, aliases, and merge keys are forbidden (" (string/trim out) " found)")))))))

(defn- validate-documents!
  [root citena-schemas registry-files docs]
  (step! "Malli schema validation (canonical, harness, experiment specs) + external citena schemas")
  (let [paired (mapv (fn [rel]
                       (let [target (schemas/schema-key-for-path rel)]
                         (when (nil? target)
                           (fail! (str "no schema pairing for " rel)))
                         {:rel rel :target target}))
                     registry-files)
        external-groups (group-by :target (filter #(contains? external-schema-files (:target %)) paired))
        malli-entries (remove #(contains? external-schema-files (:target %)) paired)]
    (doseq [[target schema-file] external-schema-files
            :let [rels (mapv :rel (get external-groups target))]
            :when (seq rels)]
      (apply run-cmd! {:dir root}
             "check-jsonschema" "--quiet" "--schemafile"
             (str (fs/path citena-schemas schema-file))
             rels))
    (doseq [{:keys [rel]} (get external-groups :external/ledger)]
      (doseq [[idx entry] (map-indexed vector (get-in docs [rel "entries"]))]
        (let [details (or (get entry "details") {})
              res (schemas/validate :ahs/ExperimentDetails details)]
          (when-not (:ok? res)
            (binding [*out* *err*]
              (println (format-schema-errors (str rel "#entries[" idx "].details") (:errors res))))
            (fail! (str "ledger details violate :ahs/ExperimentDetails: " rel))))))
    (doseq [{:keys [rel target]} malli-entries]
      (let [res (schemas/validate target (get docs rel))]
        (when-not (:ok? res)
          (binding [*out* *err*]
            (println (format-schema-errors rel (:errors res))))
          (fail! (str "Malli schema validation failed for " rel " (" target ")")))))))

(defn- validate-citations!
  [root citena-schemas work-dir harness-leaves harness-metas docs]
  (step! "citations extraction against citena citations.schema.json")
  (let [extracted (extract-citations (map #(get docs %) harness-leaves)
                                     (map #(get docs %) harness-metas))
        citations-path (str (fs/path work-dir "citations.yaml"))
        {:keys [out]} (run-cmd! {:dir root :in (json/generate-string extracted)}
                                "yq" "--input-format=json" "--output-format=yaml" "--prettyPrint" ".")]
    (spit citations-path (str (string/trim-newline out) "\n"))
    (run-cmd! {:dir root}
              "check-jsonschema" "--quiet" "--schemafile"
              (str (fs/path citena-schemas "citations.schema.json"))
              citations-path)
    (println (str "    " (count (get extracted "citations")) " citations (claim-level + provenance)"))
    citations-path))

(defn- validate-refs!
  [docs]
  (step! "cross-file referential integrity (registry.refs/check-all)")
  (let [errs (refs/check-all docs)]
    (when (seq errs)
      (binding [*out* *err*]
        (doseq [e errs] (println e)))
      (fail! (str (count errs) " referential integrity error(s)")))))

(defn- validate-citena!
  [root citena-schemas work-dir citations-path ledgers]
  (when (fs/regular-file? (fs/path root "citena" "sources.yaml"))
    (step! "citena verify (offline, clockless, default strict, public-only, full digest verification)")
    (let [args (cond-> ["citena" "verify" "--public-only" "--format" "json"
                        "--citations" citations-path]
                 (seq ledgers)
                 (into (mapcat (fn [l] ["--ledger" l]) ledgers)))
          {:keys [exit out err]} (apply run-cmd! {:dir root :allow-fail? true} args)
          report (when (seq (string/trim out))
                   (try
                     (json/parse-string out)
                     (catch Exception _ nil)))
          eval-res (evaluate-citena-report exit report)]
      (when (map? report)
        (let [report-path (str (fs/path work-dir "verify-report.json"))]
          (spit report-path out)
          (run-cmd! {:dir root}
                    "check-jsonschema" "--quiet" "--schemafile"
                    (str (fs/path citena-schemas "verify-report.schema.json"))
                    report-path)))
      (when-not (:ok? eval-res)
        (binding [*out* *err*]
          (when (seq out) (println out))
          (when (seq err) (println err))
          (doseq [r (:reasons eval-res)] (println (str "    - " r))))
        (fail! (str "citena verify exited " exit)))
      (println (str "    digest & public-only OK; unused witnesses: " (:unused eval-res)
                    "; ledgers: " (:ledgers eval-res))))))

(defn -main
  [& args]
  (let [citena-schemas (System/getenv "CITENA_SCHEMAS")
        root (str (fs/canonicalize (or (first args) ".")))]
    (when (string/blank? citena-schemas)
      (fail! "set CITENA_SCHEMAS to the citena schema bundle directory"))
    (let [work-dir (fs/create-temp-dir {:prefix "ahs-validate-"})]
      (try
        (validate-exported-schemas! root work-dir)
        (let [registry-files (discover-registry-files root)]
          (if (empty? registry-files)
            (step! "no registry YAML files; nothing to validate")
            (let [ledgers (vec (filter #(re-matches #"^experiments/[^/]+/[^/]+/results\.yaml$" %) registry-files))
                  harness-leaves (vec (filter #(and (re-matches #"^harnesses/[^/]+/[^/]+\.yaml$" %)
                                                    (not (string/ends-with? % "/meta.yaml")))
                                              registry-files))
                  harness-metas (vec (filter #(re-matches #"^harnesses/[^/]+/meta\.yaml$" %) registry-files))]
              (step! "yamllint (strict YAML 1.2 profile)")
              (apply run-cmd! {:dir root} "yamllint" "--strict" "--config-file" ".yamllint.yaml" registry-files)
              (validate-anchors! root registry-files)
              (let [docs (into (sorted-map)
                               (map (fn [rel] [rel (parse-yaml-1-2! root rel)]))
                               registry-files)]
                (validate-documents! root citena-schemas registry-files docs)
                (let [citations-path (validate-citations! root citena-schemas work-dir harness-leaves harness-metas docs)]
                  (validate-refs! docs)
                  (validate-citena! root citena-schemas work-dir citations-path ledgers)))
              (step! "registry valid"))))
        (finally
          (fs/delete-tree work-dir))))))

(when (= *file* (System/getProperty "babashka.file"))
  (apply -main *command-line-args*))
