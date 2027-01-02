(ns schemas.core
  "Authoritative Malli schema registry, validator, and offline Draft 2020-12 JSON Schema exporter."
  (:require
   [cheshire.core :as json]
   [clojure.string :as string]
   [clojure.walk :as walk]
   [malli.core :as m]
   [malli.error :as me]
   [malli.json-schema :as json-schema]
   [malli.registry :as mr]
   [schemas.canonical :as canonical]
   [schemas.common :as common]
   [schemas.harness :as harness]))

(def json-schema-draft
  "JSON Schema Draft 2020-12 metaschema URI."
  "https://json-schema.org/draft/2020-12/schema")

(def defs-prefix
  "Local JSON Pointer prefix for Draft 2020-12 definitions."
  "#/$defs/")

(def ^:private compiled-definitions
  "Compiled multi-document registry Malli schemas exported in `registry.schema.json`."
  {:ahs/CompiledCanonical
   (common/closed-map
    {:json-schema/description "All canonical vocabulary documents keyed by filename stem."}
    [["index" [:ref :ahs/RegistryIndex]]
     ["traits" [:ref :ahs/CanonicalTraits]]
     ["tools" [:ref :ahs/CanonicalTools]]
     ["lifecycle" [:ref :ahs/CanonicalLifecycle]]
     ["discovery" [:ref :ahs/CanonicalDiscovery]]
     ["plugins" [:ref :ahs/CanonicalPlugins]]
     ["permissions-sandbox" [:ref :ahs/CanonicalPermissionsSandbox]]
     ["observability" [:ref :ahs/CanonicalObservability]]])

   :ahs/CompiledHarness
   (common/closed-map
    {:json-schema/description "Per-harness metadata and six domain leaves keyed by filename stem."}
    [["meta" [:ref :ahs/HarnessMeta]]
     ["tools" [:ref :ahs/HarnessTools]]
     ["lifecycle" [:ref :ahs/HarnessLifecycle]]
     ["discovery" [:ref :ahs/HarnessDiscovery]]
     ["plugins" [:ref :ahs/HarnessPlugins]]
     ["permissions-sandbox" [:ref :ahs/HarnessPermissionsSandbox]]
     ["observability" [:ref :ahs/HarnessObservability]]])

   :ahs/CompiledExperimentLedger
   [:map {:json-schema/description "Citena observation ledger (schema validated separately by citena ledger.schema.json)."}
    ["schema_version" [:ref :ahs/SchemaVersion]]
    ["entries" [:vector [:map]]]]

   :ahs/SideEffectProfileProjection
   (common/closed-map
    {:json-schema/description "Compiled side-effect profile mapping canonical tool classes and per-harness native tool names."}
    [["description" [:ref :ahs/Text]]
     ["tool_classes" (common/unique-vec [:ref :ahs/ToolClassId])]
     ["by_harness" (common/map-of [:ref :ahs/HarnessId] (common/unique-vec [:ref :ahs/Text]))]])

   :ahs/EventModeCapability
   (common/closed-map
    {:json-schema/description "Resolved support and wire encodings for one canonical hook mode on a harness lifecycle event."}
    [["supported" :boolean]
     ["matched_capabilities" (common/unique-vec [:ref :ahs/SnakeId])]
     ["decision_encodings" (common/map-of [:ref :ahs/SnakeId] [:ref :ahs/Text])]
     ["fallback_mode" {:optional true} [:ref :ahs/HookMode]]])

   :ahs/EventCapabilityProjection
   (common/closed-map
    {:json-schema/description "Per-event mode capability projection for one harness."}
    [["verification_status" [:ref :ahs/VerificationStatus]]
     ["native_name" [:maybe [:ref :ahs/Text]]]
     ["modes" (common/map-of {:min 1} [:ref :ahs/HookMode] [:ref :ahs/EventModeCapability])]])

   :ahs/CompiledProjections
   (common/closed-map
    {:json-schema/description "Pre-joined IFD-free projections for side-effect profiles and per-harness (event, mode) hook capabilities."}
    [["side_effect_profiles" (common/map-of [:ref :ahs/SnakeId] [:ref :ahs/SideEffectProfileProjection])]
     ["hook_capabilities" (common/map-of [:ref :ahs/HarnessId]
                                         (common/map-of [:ref :ahs/EventId] [:ref :ahs/EventCapabilityProjection]))]])

   :ahs/CompiledRegistry
   (common/closed-map
    {:json-schema/title "Compiled agent-harness-specs JSON registry (dist/registry.json)"}
    [["schema_version" [:ref :ahs/SchemaVersion]]
     ["canonical" [:ref :ahs/CompiledCanonical]]
     ["harnesses" (common/map-of {:min 1} [:ref :ahs/HarnessId] [:ref :ahs/CompiledHarness])]
     ["experiments" (common/map-of [:re #"^[a-z-]+/[a-z0-9-]+$"] [:ref :ahs/CompiledExperimentLedger])]
     ["projections" [:ref :ahs/CompiledProjections]]])})

(def registry-definitions
  "Complete immutable map of all agent-harness-specs Malli schema definitions."
  (merge common/definitions
         canonical/definitions
         harness/definitions
         compiled-definitions))

(def export-roots
  "Maps exported document `.schema.json` relative paths to their root Malli schema keys."
  (array-map
   "registry.schema.json" :ahs/CompiledRegistry
   "registry-index.schema.json" :ahs/RegistryIndex
   "experiment-spec.schema.json" :ahs/ExperimentSpec
   "experiment-details.schema.json" :ahs/ExperimentDetails
   "canonical/traits.schema.json" :ahs/CanonicalTraits
   "canonical/tools.schema.json" :ahs/CanonicalTools
   "canonical/lifecycle.schema.json" :ahs/CanonicalLifecycle
   "canonical/discovery.schema.json" :ahs/CanonicalDiscovery
   "canonical/plugins.schema.json" :ahs/CanonicalPlugins
   "canonical/permissions-sandbox.schema.json" :ahs/CanonicalPermissionsSandbox
   "canonical/observability.schema.json" :ahs/CanonicalObservability
   "harness/meta.schema.json" :ahs/HarnessMeta
   "harness/tools.schema.json" :ahs/HarnessTools
   "harness/lifecycle.schema.json" :ahs/HarnessLifecycle
   "harness/discovery.schema.json" :ahs/HarnessDiscovery
   "harness/plugins.schema.json" :ahs/HarnessPlugins
   "harness/permissions-sandbox.schema.json" :ahs/HarnessPermissionsSandbox
   "harness/observability.schema.json" :ahs/HarnessObservability))

(def ^:private canonical-file->schema-key
  {"canonical/index.yaml" :ahs/RegistryIndex
   "canonical/traits.yaml" :ahs/CanonicalTraits
   "canonical/tools.yaml" :ahs/CanonicalTools
   "canonical/lifecycle.yaml" :ahs/CanonicalLifecycle
   "canonical/discovery.yaml" :ahs/CanonicalDiscovery
   "canonical/plugins.yaml" :ahs/CanonicalPlugins
   "canonical/permissions-sandbox.yaml" :ahs/CanonicalPermissionsSandbox
   "canonical/observability.yaml" :ahs/CanonicalObservability})

(def ^:private harness-leaf->schema-key
  {"meta.yaml" :ahs/HarnessMeta
   "tools.yaml" :ahs/HarnessTools
   "lifecycle.yaml" :ahs/HarnessLifecycle
   "discovery.yaml" :ahs/HarnessDiscovery
   "plugins.yaml" :ahs/HarnessPlugins
   "permissions-sandbox.yaml" :ahs/HarnessPermissionsSandbox
   "observability.yaml" :ahs/HarnessObservability})

(defn schema-key-for-path
  "Returns the validation target for repo-relative `path`:
  a Malli `:ahs/*` schema key, `:external/citena-config`, `:external/sources`,
  `:external/watch`, `:external/ledger`, or `nil` when no pairing exists."
  [path]
  (cond
    (= path "citena/citena.yaml") :external/citena-config
    (= path "citena/sources.yaml") :external/sources
    (= path "citena/watch.yaml") :external/watch
    (= path "citena/watch.lock.yaml") :external/watch-lock
    (contains? canonical-file->schema-key path) (get canonical-file->schema-key path)
    (re-matches #"^harnesses/[^/]+/[^/]+\.yaml$" path)
    (get harness-leaf->schema-key (last (string/split path #"/")))
    (re-matches #"^experiments/[^/]+/[^/]+/spec\.yaml$" path) :ahs/ExperimentSpec
    (re-matches #"^experiments/[^/]+/[^/]+/results\.yaml$" path) :external/ledger
    :else nil))

(def ^:private def-name->schema-key
  (into {}
        (map (fn [k] [(common/ref-key->def-name k) k]))
        (keys registry-definitions)))

(defn- malli-registry
  [definitions]
  (mr/composite-registry (m/default-schemas) definitions))

(defn schema-for
  "Compiles the Malli schema for `schema-key` against `definitions`."
  ([schema-key]
   (schema-for schema-key registry-definitions))
  ([schema-key definitions]
   (m/schema [:ref schema-key] {:registry (malli-registry definitions)})))

(defn- explain->errors
  [explanation]
  (let [with-msgs (me/with-error-messages explanation)
        fallback (pr-str (me/humanize explanation))]
    (mapv (fn [{:keys [in message]}]
            {:path (vec in)
             :message (or message fallback)})
          (:errors with-msgs))))

(defn validate
  "Validates `value` against `schema-key`, returning `{:ok? true :value value}`
  or `{:ok? false :errors [{:path [...] :message \"...\"}]}`."
  ([schema-key value]
   (validate schema-key value registry-definitions))
  ([schema-key value definitions]
   (let [compiled (schema-for schema-key definitions)]
     (if-let [explanation (m/explain compiled value)]
       {:ok? false
        :errors (explain->errors explanation)}
       {:ok? true
        :value value}))))

(defn- normalize-ref-string
  [s]
  (-> s
      (string/replace #"^#/definitions/" defs-prefix)
      (string/replace #"^#/$defs/" defs-prefix)))

(defn- simplify-all-of
  [node]
  (if (and (map? node) (contains? node "allOf") (vector? (get node "allOf")))
    (let [items (vec (remove #(and (map? %) (empty? %)) (get node "allOf")))
          other-keys (dissoc node "allOf")]
      (cond
        (empty? items) other-keys
        (and (= 1 (count items)) (map? (first items)) (empty? other-keys)) (first items)
        (and (= 1 (count items)) (map? (first items)) (not (contains? (first items) "allOf")))
        (merge other-keys (first items))
        :else (assoc other-keys "allOf" items)))
    node))

(defn- collect-and-normalize
  "Pure recursive normalization rewriting keywords/regexes, collapsing `#/definitions/`
  to `#/$defs/`, collecting nested definitions, and simplifying pure-`:fn` `allOf` wrappers."
  [node collected]
  (cond
    (map? node)
    (let [nested (merge (get node :$defs)
                        (get node :definitions)
                        (get node "$defs")
                        (get node "definitions"))
          [collected' _]
          (if (map? nested)
            (reduce-kv (fn [[acc _] k v]
                         (let [dk (common/ref-key->def-name k)]
                           (if (contains? acc dk)
                             [acc nil]
                             (let [[acc' v'] (collect-and-normalize v acc)]
                               [(assoc acc' dk v') nil]))))
                       [collected nil]
                       nested)
            [collected nil])
          cleaned (dissoc node :$defs :definitions "$defs" "definitions")
          [collected'' rebuilt]
          (reduce-kv (fn [[acc m] k v]
                       (let [nk (if (keyword? k) (name k) (str k))]
                         (cond
                           (and (= nk "$ref") (string? v))
                           [acc (assoc m nk (normalize-ref-string v))]

                           (and (= nk "const") (keyword? v))
                           [acc (assoc m nk (name v))]

                           :else
                           (let [[acc' v'] (collect-and-normalize v acc)]
                             [acc' (assoc m nk v')]))))
                     [collected' {}]
                     cleaned)]
      [collected'' (simplify-all-of rebuilt)])

    (vector? node)
    (reduce (fn [[acc out] item]
              (let [[acc' item'] (collect-and-normalize item acc)]
                [acc' (conj out item')]))
            [collected []]
            node)

    (instance? java.util.regex.Pattern node)
    [collected (.pattern ^java.util.regex.Pattern node)]

    (keyword? node)
    [collected (name node)]

    :else
    [collected node]))

(defn- collect-local-ref-names
  [node]
  (cond
    (map? node)
    (into (let [r (get node "$ref")]
            (if (and (string? r) (string/starts-with? r defs-prefix))
              #{(subs r (count defs-prefix))}
              #{}))
          (mapcat collect-local-ref-names (vals node)))

    (sequential? node)
    (into #{} (mapcat collect-local-ref-names node))

    :else #{}))

(defn- close-referenced-defs
  "Ensures every `#/$defs/<name>` referenced anywhere (including `propertyNames`)
  is present in `defs`, transforming referenced schemas transitively."
  [root defs definitions]
  (loop [acc defs]
    (let [needed (into (collect-local-ref-names root)
                       (collect-local-ref-names acc))
          missing (remove #(contains? acc %) needed)]
      (if (empty? missing)
        acc
        (let [next-acc
              (reduce (fn [m def-name]
                        (if-let [sk (get def-name->schema-key def-name)]
                          (let [compiled (schema-for sk definitions)
                                raw (json-schema/transform compiled {::json-schema/definitions-path defs-prefix})
                                [sub-defs sub-root] (collect-and-normalize raw m)
                                ;; Unwrap self-ref when Malli returns {"$ref" "#/$defs/<def-name>"}
                                resolved (if (= (get sub-root "$ref") (str defs-prefix def-name))
                                           (get sub-defs def-name sub-root)
                                           sub-root)]
                            (assoc sub-defs def-name resolved))
                          m))
                      acc
                      missing)]
          (if (= next-acc acc)
            acc
            (recur next-acc)))))))

(defn- references-ref?
  [node ref-uri]
  (cond
    (map? node) (or (= ref-uri (get node "$ref"))
                    (boolean (some #(references-ref? % ref-uri) (vals node))))
    (sequential? node) (boolean (some #(references-ref? % ref-uri) node))
    :else false))

(defn- sort-keys-deep
  [node]
  (walk/postwalk
   (fn [x]
     (if (map? x)
       (into (sorted-map-by (fn [a b] (compare (str a) (str b)))) x)
       x))
   node))

(defn find-remote-ids
  "Returns a vector of `{:path [...] :$id \"...\"}` for any remote `$id` URL in `node`."
  ([node] (find-remote-ids node []))
  ([node path]
   (cond
     (map? node)
     (into []
           (mapcat (fn [[k v]]
                     (let [ks (if (keyword? k) (name k) (str k))
                           p (conj path ks)]
                       (concat
                        (when (and (= ks "$id") (string? v) (re-find #"^https?://" v))
                          [{:path p :$id v}])
                        (find-remote-ids v p)))))
           node)

     (sequential? node)
     (into []
           (mapcat (fn [[idx v]] (find-remote-ids v (conj path idx))))
           (map-indexed vector node))

     :else [])))

(defn- assert-no-remote-id!
  [schema-doc]
  (when-let [hits (seq (find-remote-ids schema-doc))]
    (throw (ex-info "Exported JSON Schema must not contain a remote $id URL"
                    {:hits (vec hits)}))))

(defn transform-root-schema
  "Transforms `schema-key` into a self-contained Draft 2020-12 JSON Schema map."
  ([schema-key]
   (transform-root-schema schema-key registry-definitions))
  ([schema-key definitions]
   (let [compiled (schema-for schema-key definitions)
         raw (json-schema/transform compiled {::json-schema/definitions-path defs-prefix})
         [defs root] (collect-and-normalize raw {})
         top-ref (get root "$ref")
         [unwrapped-root remaining-defs]
         (if (and top-ref
                  (= 1 (count root))
                  (string/starts-with? top-ref defs-prefix))
           (let [def-name (subs top-ref (count defs-prefix))
                 target (get defs def-name)
                 rest-defs (dissoc defs def-name)]
             (if (and (map? target) (not (references-ref? defs top-ref)))
               [target rest-defs]
               [root defs]))
           [root defs])
         closed-defs (close-referenced-defs unwrapped-root remaining-defs definitions)
         final-doc (cond-> (assoc unwrapped-root "$schema" json-schema-draft)
                     (seq closed-defs) (assoc "$defs" closed-defs))
         sorted (sort-keys-deep final-doc)]
     (assert-no-remote-id! sorted)
     sorted)))

(defn transform-common-schema
  "Builds the shared `common.schema.json` Draft 2020-12 definitions document."
  ([]
   (transform-common-schema registry-definitions))
  ([definitions]
   (let [defs (reduce (fn [acc k]
                        (let [def-name (common/ref-key->def-name k)
                              compiled (schema-for k definitions)
                              raw (json-schema/transform compiled {::json-schema/definitions-path defs-prefix})
                              [sub-defs sub-root] (collect-and-normalize raw acc)
                              resolved (if (= (get sub-root "$ref") (str defs-prefix def-name))
                                         (get sub-defs def-name sub-root)
                                         sub-root)]
                          (assoc sub-defs def-name resolved)))
                      {}
                      (keys common/definitions))
         closed-defs (close-referenced-defs {} defs definitions)
         doc (sort-keys-deep
              {"$schema" json-schema-draft
               "title" "agent-harness-specs shared definitions"
               "description" "Reusable offline primitives referenced by every canonical and harness schema."
               "$defs" closed-defs})]
     (assert-no-remote-id! doc)
     doc)))

(defn export-json-schemas
  "Exports all 19 offline Draft 2020-12 JSON Schemas as a sorted map of
  `{\"relative/path.schema.json\" \"<pretty JSON with trailing newline>\"}`."
  ([]
   (export-json-schemas registry-definitions))
  ([definitions]
   (let [render #(str (json/generate-string % {:pretty true}) "\n")
         doc-schemas (into {}
                           (map (fn [[rel-path schema-key]]
                                  [rel-path (render (transform-root-schema schema-key definitions))]))
                           export-roots)]
     (into (sorted-map)
           (assoc doc-schemas "common.schema.json" (render (transform-common-schema definitions)))))))
