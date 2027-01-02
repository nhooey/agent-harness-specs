(ns registry.refs
  "Pure cross-file referential integrity checks over parsed registry documents (zero I/O)."
  (:require
   [clojure.set :as set]
   [clojure.string :as string]
   [schemas.core :as schemas]))

(defn- key-set
  [m]
  (if (map? m) (set (keys m)) #{}))

(defn- keyset-errors
  [path label have want]
  (let [have-set (set have)
        want-set (set want)]
    (concat
     (for [k (sort (set/difference want-set have-set))]
       (str path ": missing " label " " k))
     (for [k (sort (set/difference have-set want-set))]
       (str path ": unknown " label " " k)))))

(defn- flatten-non-nil
  [x]
  (cond
    (nil? x) []
    (sequential? x) (mapcat flatten-non-nil x)
    (set? x) (mapcat flatten-non-nil x)
    :else [x]))

(defn- ref-errors
  [path label vals allowed]
  (let [allowed-set (set allowed)]
    (for [v (flatten-non-nil vals)
          :when (not (contains? allowed-set v))]
      (str path ": unknown " label " " v))))

(defn- supported?
  [m]
  (contains? #{"verified" "partial"} (get m "verification_status")))

(defn- all-maps
  "Returns a lazy sequence of every nested map inside `node`."
  [node]
  (cond
    (map? node) (cons node (mapcat all-maps (vals node)))
    (sequential? node) (mapcat all-maps node)
    :else nil))

(defn- privacy-errors
  [docs]
  (letfn [(walk-node [doc-path node path-segs]
            (cond
              (map? node)
              (mapcat (fn [[k v]] (walk-node doc-path v (conj path-segs (str k)))) node)

              (sequential? node)
              (mapcat (fn [[i v]] (walk-node doc-path v (conj path-segs (str i))))
                      (map-indexed vector node))

              (and (string? node) (re-find #"(/Users/|/home/)" node))
              [(str doc-path ": private host path at " (string/join "." path-segs))]

              :else nil))]
    (mapcat (fn [[p data]] (walk-node p data [])) docs)))

(defn- sources-errors
  [docs sources]
  (let [doc-paths (keys docs)
        allowed-kinds #{"vcs_file" "web_doc" "local_cli" "experiment"}]
    (mapcat
     (fn [[id entry]]
       (let [w (get entry "witness")
             kind (get w "kind")
             wid (get w "witness_id")
             priv? (boolean (get w "private" false))
             vis (get w "visibility" "public")
             exp-id (get w "experiment_id")]
         (concat
          (when-not (contains? allowed-kinds kind)
            [(str "citena/sources.yaml: " id " uses non-public witness kind " kind)])
          (when (and (some? wid) (not= wid id))
            [(str "citena/sources.yaml: " id " witness_id " wid " differs from key")])
          (when (or priv? (not= vis "public"))
            [(str "citena/sources.yaml: " id " is not public")])
          (when (and (= kind "experiment")
                     (not-any? #(string/ends-with? % (str "/" exp-id "/spec.yaml")) doc-paths))
            [(str "citena/sources.yaml: " id " references missing experiment spec " exp-id)]))))
     (get sources "sources"))))

(defn- unused-witness-errors
  [docs source-ids watch-doc]
  (let [used-from-docs
        (into #{}
              (mapcat (fn [m]
                        (concat
                         (map #(get % "source_id") (get m "citations"))
                         (get m "version_source_ids")
                         (get-in m ["verification" "source_ids"]))))
              (mapcat all-maps (vals docs)))
        used-from-watch (into #{} (map #(get % "source_id")) (get watch-doc "watch"))
        used (set/union used-from-docs used-from-watch)]
    (for [id (sort (set/difference source-ids used))]
      (str "citena/sources.yaml: " id " is never referenced"))))

(defn- harness-leaf-record
  [[path data]]
  (when-let [[_ harness leaf] (re-matches #"^harnesses/([^/]+)/([^/]+)\.yaml$" path)]
    {:path path
     :harness harness
     :leaf leaf
     :data data}))

(defn- path-placeholder-tokens
  [data]
  (let [path-keys #{"path" "drop_in_dir" "config_files" "config_paths"}]
    (for [m (all-maps data)
          [k v] m
          :when (contains? path-keys k)
          s (cond
              (string? v) [v]
              (sequential? v) (filter string? v)
              :else nil)
          tok (re-seq #"\$[A-Z][A-Z0-9_]*" s)]
      tok)))

(defn- common-harness-errors
  [{:keys [path harness data]} source-ids placeholder-tokens]
  (let [maps (all-maps data)
        citation-source-ids (for [m maps
                                  :when (contains? m "citations")
                                  c (get m "citations")]
                              (get c "source_id"))
        bad-unsupported
        (filter (fn [m]
                  (and (contains? m "verification_status")
                       (or (contains? m "native_name")
                           (contains? m "mappings")
                           (contains? m "locations"))
                       (= "unsupported" (get m "verification_status"))
                       (or (some? (get m "native_name"))
                           (seq (get m "mappings"))
                           (seq (get m "locations")))))
                maps)]
    (concat
     (when (not= (get data "harness") harness)
       [(str path ": harness " (get data "harness") " differs from directory " harness)])
     (ref-errors path "source_id"
                 [(get data "version_source_ids")
                  (get-in data ["verification" "source_ids"])]
                 source-ids)
     (ref-errors path "citation source_id" citation-source-ids source-ids)
     (when (seq bad-unsupported)
       [(str path ": " (count bad-unsupported)
             " unsupported entr(ies) still declare native names, mappings, or locations")])
     (ref-errors path "path placeholder" (path-placeholder-tokens data) placeholder-tokens))))

(defn- canonical-traits-errors
  [traits events caps enforcement-ids obs plug]
  (when traits
    (let [p "canonical/traits.yaml"
          det (key-set (get traits "determinism_classes"))
          lat (key-set (get traits "latency_classes"))
          tel-channels (key-set (get obs "telemetry_channels"))
          plug-surfaces (key-set (get plug "surfaces"))
          orders (map #(get % "order") (vals (get traits "fallback_layers")))
          dup-orders (for [[ord cnt] (frequencies orders) :when (> cnt 1)] ord)]
      (concat
       (mapcat (fn [b]
                 (concat
                  (ref-errors p "event" (get b "event") events)
                  (ref-errors p "capability" (get b "capabilities") caps)))
               (vals (get traits "portable_baseline")))
       (mapcat (fn [t]
                 (let [req (get t "requires")]
                   (concat
                    (ref-errors p "event" (get req "events") events)
                    (ref-errors p "capability" (get req "capabilities") caps)
                    (ref-errors p "telemetry channel" (get req "telemetry_channels") tel-channels)
                    (ref-errors p "plugin surface" (get req "plugin_surfaces") plug-surfaces))))
               (vals (get traits "traits")))
       (mapcat (fn [layer]
                 (concat
                  (ref-errors p "determinism class" (get layer "determinism") det)
                  (ref-errors p "latency class" (get layer "latency") lat)
                  (ref-errors p "enforcement id" (get-in layer ["binds_to" "enforcement"]) enforcement-ids)
                  (ref-errors p "event" (get-in layer ["binds_to" "events"]) events)))
               (vals (get traits "fallback_layers")))
       (for [ord (sort dup-orders)]
         (str p ": fallback layer order " ord " is not unique"))))))

(defn- canonical-lifecycle-errors
  [life caps trait-ids]
  (when life
    (let [p "canonical/lifecycle.yaml"
          domains (key-set (get life "domains"))
          bk (key-set (get life "boundary_kinds"))
          hook-modes (set (get life "hook_modes"))
          mode-caps (get life "hook_mode_capabilities")
          mode-aliases (get life "hook_mode_aliases")]
      (concat
       (keyset-errors p "hook mode capability" (key-set mode-caps) hook-modes)
       (mapcat (fn [[m spec]]
                 (ref-errors p (str "capability for hook mode " m)
                             (get spec "any_of_capabilities")
                             caps))
               mode-caps)
       (for [[alias target] mode-aliases
             :when (contains? hook-modes alias)]
         (str p ": hook_mode_aliases key " alias " collides with canonical hook_modes"))
       (ref-errors p "hook mode alias target" (vals mode-aliases) hook-modes)
       (mapcat (fn [[id ev]]
                 (let [prefix (first (string/split id #"\."))]
                   (concat
                    (when (not= prefix (get ev "domain"))
                      [(str p ": " id " prefix differs from domain " (get ev "domain"))])
                    (ref-errors p "domain" (get ev "domain") domains)
                    (ref-errors p "boundary kind" (get ev "boundary_kind") bk)
                    (ref-errors p "capability" (get ev "supported_capabilities") caps)
                    (ref-errors p "trait" (get ev "associated_trait") trait-ids))))
               (get life "events"))))))

(defn- canonical-tools-errors
  [tools]
  (when tools
    (let [p "canonical/tools.yaml"
          profiles (key-set (get tools "side_effect_profiles"))
          slots (key-set (get tools "argument_slots"))]
      (mapcat (fn [t]
                (concat
                 (ref-errors p "side effect profile" (get t "side_effect") profiles)
                 (ref-errors p "argument slot" (get t "slots") slots)))
              (vals (get tools "tools"))))))

(defn- canonical-perm-errors
  [perm traits]
  (when perm
    (let [p "canonical/permissions-sandbox.yaml"
          layers (key-set (get traits "fallback_layers"))]
      (mapcat #(ref-errors p "fallback layer" (get % "fallback_layer") layers)
              (concat (vals (get perm "rule_classes"))
                      (vals (get perm "sandbox_capabilities")))))))

(defn- canonical-discovery-errors
  [disc index]
  (when (and disc index)
    (let [registered (key-set (get index "harnesses"))]
      (mapcat #(ref-errors "canonical/discovery.yaml" "harness" (get % "harness") registered)
              (vals (get disc "root_env_overrides"))))))

(defn- check-harness-tools
  [p data tools tool-ids]
  (concat
   (keyset-errors p "tool class" (key-set (get data "tools")) tool-ids)
   (mapcat (fn [[id entry]]
             (let [allowed-slots (set (get-in tools ["tools" id "slots"]))]
               (concat
                (ref-errors p (str "argument slot for " id)
                            (mapcat #(keys (get % "argument_paths")) (get entry "mappings"))
                            allowed-slots)
                (when (and (supported? entry) (empty? (get entry "mappings")))
                  [(str p ": " id " is " (get entry "verification_status") " without mappings")]))))
           (get data "tools"))))

(defn- check-harness-lifecycle
  [p data traits life events caps trait-ids scopes]
  (let [mapped-events (get data "events")]
    (concat
     (keyset-errors p "event" (key-set mapped-events) events)
     (keyset-errors p "trait" (key-set (get data "traits")) trait-ids)
     (ref-errors p "scope" (keys (get-in data ["execution_model" "fail_policy" "by_scope"])) scopes)
     (for [[b spec] (get traits "portable_baseline")
           :let [ev-id (get spec "event")
                 req-caps (get spec "capabilities")
                 m (get mapped-events ev-id)
                 have-caps (set (get m "capabilities"))]
           :when (not (and (supported? m)
                           (every? have-caps req-caps)))]
       (str p ": violates " b " (" ev-id " needs " (string/join ", " req-caps) ")"))
     (mapcat (fn [[id entry]]
               (let [allowed-caps (set (get-in life ["events" id "supported_capabilities"]))
                     status (get entry "verification_status")]
                 (concat
                  (ref-errors p (str "capability for " id)
                              [(get entry "capabilities")
                               (keys (get entry "decision_encodings"))]
                              allowed-caps)
                  (when (and (supported? entry) (nil? (get entry "native_name")))
                    [(str p ": " id " is " status " without native_name")])
                  (when (and (= status "unsupported")
                             (or (seq (get entry "capabilities"))
                                 (seq (get entry "decision_encodings"))))
                    [(str p ": " id " is unsupported but declares capabilities or decision encodings")]))))
             mapped-events)
     (ref-errors p "nearest event"
                 (map #(get % "nearest_event") (vals (get data "harness_exclusives")))
                 events)
     (ref-errors p "capability"
                 (map #(get % "capabilities") (vals (get data "harness_exclusives")))
                 caps))))

(defn- check-harness-discovery
  [p harness data disc scopes]
  (let [root-ov-defs (get disc "root_env_overrides")]
    (concat
     (keyset-errors p "artifact class" (key-set (get data "artifacts")) (key-set (get disc "artifact_classes")))
     (keyset-errors p "symlink attribute" (key-set (get data "symlinks")) (key-set (get disc "symlink_attributes")))
     (ref-errors p "discovery layer" (get data "discovery_layer") (key-set (get disc "discovery_layers")))
     (ref-errors p "root env override" (keys (get data "root_env_overrides")) (key-set root-ov-defs))
     (for [k (keys (get data "root_env_overrides"))
           :let [owner (get-in root-ov-defs [k "harness"] harness)]
           :when (not= owner harness)]
       (str p ": root env override " k " belongs to " owner))
     (mapcat (fn [[id art]]
               (let [locs (get art "locations")]
                 (concat
                  (ref-errors p "scope" [(get art "precedence") (get art "precedence_order") (map #(get % "scope") locs)] scopes)
                  (ref-errors p "collision mode" (get art "collision_mode") (key-set (get disc "collision_modes")))
                  (ref-errors p "reload mode" (get art "reload") (key-set (get disc "reload_modes")))
                  (ref-errors p "traversal mode" (map #(get % "traversal_mode") locs) (key-set (get disc "traversal_modes")))
                  (ref-errors p "manifest tier" (map #(get % "manifest_tier") locs) (key-set (get disc "manifest_tiers")))
                  (ref-errors p "file format" (map #(get % "file_format") locs) (key-set (get disc "file_formats")))
                  (ref-errors p "rule trigger" (map #(get % "rule_triggers") locs) (key-set (get disc "rule_triggers")))
                  (when (and (supported? art) (empty? locs))
                    [(str p ": " id " is " (get art "verification_status") " without locations")]))))
             (get data "artifacts")))))

(defn- check-harness-plugins
  [p data plug disc scopes]
  (concat
   (keyset-errors p "plugin surface" (key-set (get data "surfaces")) (key-set (get plug "surfaces")))
   (keyset-errors p "packaging invariant" (key-set (get data "packaging")) (key-set (get plug "packaging_invariants")))
   (ref-errors p "scope" (map #(get % "scopes") (vals (get data "packaging"))) scopes)
   (ref-errors p "file format" (map #(get % "format") (vals (get data "packaging"))) (key-set (get disc "file_formats")))))

(defn- check-harness-permissions
  [p data perm traits]
  (let [surfaces (concat (vals (get data "rules")) (vals (get data "sandbox")))]
    (concat
     (keyset-errors p "rule class" (key-set (get data "rules")) (key-set (get perm "rule_classes")))
     (keyset-errors p "sandbox capability" (key-set (get data "sandbox")) (key-set (get perm "sandbox_capabilities")))
     (keyset-errors p "bypass surface" (key-set (get data "bypass_surfaces")) (key-set (get perm "bypass_surfaces")))
     (ref-errors p "determinism class" (map #(get % "determinism") surfaces) (key-set (get traits "determinism_classes")))
     (ref-errors p "bypass surface" (map #(get % "bypass_surfaces") surfaces) (key-set (get perm "bypass_surfaces"))))))

(defn- check-harness-observability
  [p data obs events tool-ids]
  (let [stores (key-set (get data "transcript_stores"))]
    (concat
     (keyset-errors p "telemetry channel" (key-set (get data "telemetry")) (key-set (get obs "telemetry_channels")))
     (keyset-errors p "signal" (key-set (get data "signals")) (key-set (get obs "signals")))
     (keyset-errors p "UI surface" (key-set (get data "ui")) (key-set (get obs "ui_surfaces")))
     (keyset-errors p "transcript element" (key-set (get data "transcript_elements")) (key-set (get obs "transcript_elements")))
     (ref-errors p "telemetry channel" (map #(get % "channels") (vals (get data "signals"))) (key-set (get obs "telemetry_channels")))
     (ref-errors p "storage format" (map #(get % "format") (vals (get data "transcript_stores"))) (key-set (get obs "storage_formats")))
     (ref-errors p "subagent storage model" (map #(get % "subagent_storage_model") (vals (get data "transcript_stores"))) (key-set (get obs "subagent_storage_models")))
     (ref-errors p "persistence fidelity" (map #(get % "persistence") (vals (get data "transcript_elements"))) (key-set (get obs "persistence_fidelity")))
     (ref-errors p "path fidelity" (map #(get % "path_fidelity") (vals (get data "transcript_elements"))) (key-set (get obs "path_fidelity")))
     (ref-errors p "hash fidelity" (map #(get % "hash_fidelity") (vals (get data "transcript_elements"))) (key-set (get obs "hash_fidelity")))
     (ref-errors p "transcript store" (map #(get % "stores") (vals (get data "transcript_elements"))) stores)
     (ref-errors p "compaction retention" (get-in data ["compaction" "retention"]) (key-set (get obs "compaction_retention")))
     (mapcat (fn [req]
               (concat
                (ref-errors p "transcript element" (get req "closes") (key-set (get obs "transcript_elements")))
                (ref-errors p "event" (get req "event") events)
                (ref-errors p "tool class" (get req "tool_class") tool-ids)
                (ref-errors p "capture priority" (get req "priority") (key-set (get obs "capture_priorities")))))
             (get data "live_capture_requirements")))))

(defn- index-errors
  [docs index leaves harness-dirs]
  (when index
    (let [registered (key-set (get index "harnesses"))
          required-leaves (conj (set (map #(get % "harness_leaf") (vals (get index "domains")))) "meta.yaml")
          traits-ref (get index "traits")
          expected-traits-malli (get schemas/export-roots "canonical/traits.schema.json")]
      (concat
       (keyset-errors "canonical/index.yaml" "harness directory" harness-dirs registered)
       (for [h (sort registered)
             :let [present (into #{}
                                 (comp (filter #(= h (:harness %)))
                                       (map #(str (:leaf %) ".yaml")))
                                 leaves)]
             missing (sort (set/difference required-leaves present))]
         (str "harnesses/" h ": missing domain leaf " missing))
       (when-not (contains? docs (get traits-ref "canonical"))
         [(str "canonical/index.yaml: missing canonical file " (get traits-ref "canonical"))])
       (when (or (not= (get traits-ref "canonical") "canonical/traits.yaml")
                 (not= (get traits-ref "canonical_schema") "canonical/traits.schema.json")
                 (not= (keyword (get traits-ref "canonical_malli")) expected-traits-malli))
         ["canonical/index.yaml: traits schema reference breaks the schemas.core pairing convention"])
       (mapcat (fn [[d entry]]
                 (let [canon (get entry "canonical")
                       canon-schema (get entry "canonical_schema")
                       canon-malli (keyword (get entry "canonical_malli"))
                       h-leaf (get entry "harness_leaf")
                       h-schema (get entry "harness_schema")
                       h-malli (keyword (get entry "harness_malli"))
                       exp-canon-schema (str "canonical/" d ".schema.json")
                       exp-h-schema (str "harness/" d ".schema.json")]
                   (concat
                    (when-not (contains? docs canon)
                      [(str "canonical/index.yaml: missing canonical file " canon)])
                    (when (or (not= [canon canon-schema h-leaf h-schema]
                                    [(str "canonical/" d ".yaml") exp-canon-schema (str d ".yaml") exp-h-schema])
                              (not= canon-malli (get schemas/export-roots exp-canon-schema))
                              (not= h-malli (get schemas/export-roots exp-h-schema)))
                      [(str "canonical/index.yaml: " d " paths or Malli keys break the schemas.core pairing convention")]))))
               (get index "domains"))))))

(defn- check-experiment-specs
  [docs registered-harnesses source-ids sources]
  (mapcat
   (fn [[path data]]
     (when-let [[_ domain id] (re-matches #"^experiments/([^/]+)/([^/]+)/spec\.yaml$" path)]
       (let [harnesses (vec (get data "harnesses"))
             probes (get data "probes")
             witness-id (get data "witness_id")
             witness (get-in sources ["sources" witness-id "witness"])]
         (concat
          (when (not= (get data "domain") domain)
            [(str path ": domain " (get data "domain") " differs from directory " domain)])
          (when (not= (get data "id") id)
            [(str path ": id " (get data "id") " differs from directory " id)])
          (ref-errors path "harness"
                      [harnesses
                       (keys probes)
                       (map #(get % "harnesses") (get data "assertions"))]
                      registered-harnesses)
          (for [h harnesses
                :when (not (contains? probes h))]
            (str path ": missing probe definition for harness " h))
          (for [h (sort (keys probes))
                :when (not (some #{h} harnesses))]
            (str path ": probe declared for unlisted harness " h))
          (for [target (get data "canary_targets")
                :let [file-part (first (string/split target #"#" 2))]
                :when (not (contains? docs file-part))]
            (str path ": canary_target references missing file " file-part))
          (when witness-id
            (concat
             (ref-errors path "witness_id" witness-id source-ids)
             (when (and witness (not= "experiment" (get witness "kind")))
               [(str path ": witness_id " witness-id " must have kind experiment")])
             (when (and witness (not= id (get witness "experiment_id")))
               [(str path ": witness_id " witness-id " experiment_id " (get witness "experiment_id") " differs from " id)])))))))
   docs))

(defn- check-experiment-ledgers
  [docs registered-harnesses source-ids]
  (mapcat
   (fn [[path data]]
     (when-let [[_ domain id] (re-matches #"^experiments/([^/]+)/([^/]+)/results\.yaml$" path)]
       (let [spec-path (str "experiments/" domain "/" id "/spec.yaml")]
         (concat
          (when-not (contains? docs spec-path)
            [(str path ": missing sibling spec " spec-path)])
          (mapcat
           (fn [entry]
             (let [details (get entry "details")
                   target (get details "canary_target")
                   file-part (when (string? target) (first (string/split target #"#" 2)))]
               (concat
                (ref-errors path "ledger harness" (get details "harness") registered-harnesses)
                (ref-errors path "ledger witness_id" (get entry "witness_ids") source-ids)
                (when (and file-part (not (contains? docs file-part)))
                  [(str path ": ledger canary_target references missing file " file-part)]))))
           (get data "entries"))))))
   docs))

(defn check-all
  "Runs all cross-file referential integrity checks over `docs` (a map of
  `{\"repo/relative/path.yaml\" parsed-data}`). Returns a sorted, deduplicated
  vector of error strings (empty when valid)."
  [docs]
  (let [sources (get docs "citena/sources.yaml")
        watch-doc (get docs "citena/watch.yaml")
        index (get docs "canonical/index.yaml")
        traits (get docs "canonical/traits.yaml")
        tools (get docs "canonical/tools.yaml")
        life (get docs "canonical/lifecycle.yaml")
        disc (get docs "canonical/discovery.yaml")
        plug (get docs "canonical/plugins.yaml")
        perm (get docs "canonical/permissions-sandbox.yaml")
        obs (get docs "canonical/observability.yaml")
        source-ids (key-set (get sources "sources"))
        registered-harnesses (key-set (get index "harnesses"))
        events (key-set (get life "events"))
        caps (key-set (get life "capabilities"))
        trait-ids (key-set (get traits "traits"))
        tool-ids (key-set (get tools "tools"))
        scopes (key-set (get disc "scopes"))
        enforcement-ids (set/union (key-set (get perm "rule_classes"))
                                   (key-set (get perm "sandbox_capabilities")))
        leaves (keep harness-leaf-record docs)
        harness-dirs (into #{} (map :harness) leaves)
        placeholder-tokens (set/union (key-set (get disc "placeholders"))
                                      (into #{} (map #(str "$" %)) (keys (get disc "root_env_overrides"))))
        errors
        (concat
         (privacy-errors docs)
         (sources-errors docs sources)
         (mapcat #(ref-errors "citena/watch.yaml" "source_id" (get % "source_id") source-ids)
                 (get watch-doc "watch"))
         (unused-witness-errors docs source-ids watch-doc)
         (mapcat #(common-harness-errors % source-ids placeholder-tokens) leaves)
         (canonical-traits-errors traits events caps enforcement-ids obs plug)
         (canonical-lifecycle-errors life caps trait-ids)
         (canonical-tools-errors tools)
         (canonical-perm-errors perm traits)
         (canonical-discovery-errors disc index)
         (mapcat (fn [{:keys [path harness leaf data]}]
                   (case leaf
                     "tools" (check-harness-tools path data tools tool-ids)
                     "lifecycle" (check-harness-lifecycle path data traits life events caps trait-ids scopes)
                     "discovery" (check-harness-discovery path harness data disc scopes)
                     "plugins" (check-harness-plugins path data plug disc scopes)
                     "permissions-sandbox" (check-harness-permissions path data perm traits)
                     "observability" (check-harness-observability path data obs events tool-ids)
                     nil))
                 leaves)
         (index-errors docs index leaves harness-dirs)
         (check-experiment-specs docs registered-harnesses source-ids sources)
         (check-experiment-ledgers docs registered-harnesses source-ids))]
    (vec (sort (distinct errors)))))
