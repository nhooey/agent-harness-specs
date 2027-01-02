(ns schemas.common
  "Shared Malli primitives and schema-composition helpers for agent-harness-specs.")

(defn ref-key->def-name
  "Converts a qualified schema key such as `:ahs/Text` to its JSON Schema `$defs` name."
  [k]
  (if (keyword? k)
    (if-let [ns-part (namespace k)]
      (str ns-part "." (name k))
      (name k))
    (str k)))

(defn unique-vec
  "Vector schema enforcing uniqueness in Malli and emitting `uniqueItems: true` in JSON Schema."
  ([item-schema]
   (unique-vec {} item-schema))
  ([opts item-schema]
   [:and
    [:vector (merge {:json-schema/uniqueItems true} opts) item-schema]
    [:fn {:error/message "items must be unique"}
     (fn [v] (= (count v) (count (distinct v))))]]))

(defn- key-schema->property-names
  [k-schema]
  (cond
    (and (vector? k-schema) (= :ref (first k-schema)))
    {"$ref" (str "#/$defs/" (ref-key->def-name (second k-schema)))}

    (and (vector? k-schema) (= :re (first k-schema)))
    (let [pat (last k-schema)]
      {"pattern" (if (instance? java.util.regex.Pattern pat)
                   (.pattern ^java.util.regex.Pattern pat)
                   (str pat))})

    :else nil))

(defn map-of
  "Map-of schema enforcing key/value schemas in Malli and emitting `propertyNames` in JSON Schema."
  ([k-schema v-schema]
   (map-of {} k-schema v-schema))
  ([opts k-schema v-schema]
   (let [prop-names (key-schema->property-names k-schema)
         map-opts (cond-> opts
                    prop-names (assoc :json-schema/propertyNames prop-names))]
     (if (seq map-opts)
       [:map-of map-opts k-schema v-schema]
       [:map-of k-schema v-schema]))))

(defn closed-map
  "Closed string-keyed map schema with optional `:min-properties` enforcement."
  ([entries]
   (closed-map {} entries))
  ([opts entries]
   (let [min-props (:min-properties opts)
         map-opts (cond-> (merge {:closed true} (dissoc opts :min-properties))
                    min-props (assoc :json-schema/minProperties min-props))
         base (into [:map map-opts] entries)]
     (if min-props
       [:and
        base
        [:fn {:error/message (str "must contain at least " min-props " propert" (if (= 1 min-props) "y" "ies"))}
         (fn [m] (and (map? m) (>= (count m) min-props)))]]
       base))))

(def claim-entries
  "Shared fields of every evidence-bearing registry claim."
  [["verification_status" [:ref :ahs/VerificationStatus]]
   ["citations" {:optional true} [:ref :ahs/Citations]]
   ["notes" {:optional true} [:ref :ahs/Text]]
   ["release_range" {:optional true} [:ref :ahs/ReleaseRange]]
   ["stability" {:optional true} [:ref :ahs/Stability]]
   ["deprecated_in" {:optional true} [:ref :ahs/Version]]
   ["feature_flag" {:optional true} [:ref :ahs/FeatureFlag]]
   ["gaps" {:optional true} [:ref :ahs/Gaps]]])

(def claim-status-all-of
  "Draft 2020-12 conditional rules mirroring `valid-claim-status?`."
  [{:if {:required ["verification_status"]
         :properties {"verification_status" {:enum ["verified" "partial"]}}}
    :then {:required ["citations"]}}
   {:if {:required ["verification_status"]
         :properties {"verification_status" {:const "unverified"}}}
    :then {:not {:required ["citations"]}}}])

(defn valid-claim-status?
  "Enforces `verification_status` <-> `citations` co-presence invariants:
  `verified`/`partial` require citations, `unverified` forbids citations,
  and `unsupported` allows optional citations."
  [m]
  (let [status (get m "verification_status")
        has-citations? (contains? m "citations")]
    (case status
      ("verified" "partial") has-citations?
      "unverified" (not has-citations?)
      "unsupported" true
      false)))

(defn claim-map
  "Closed claim schema composing shared claim fields, domain-specific fields, and status invariants."
  ([extra-entries]
   (claim-map {} extra-entries))
  ([opts extra-entries]
   [:and
    (into [:map (merge {:closed true
                        :json-schema/allOf claim-status-all-of}
                       opts)]
          (concat claim-entries extra-entries))
    [:fn {:error/message "verified and partial claims require citations; unverified claims must omit citations"}
     valid-claim-status?]]))

(def harness-header-entries
  "Envelope shared by every `harnesses/<harness>/<domain>.yaml`."
  [["schema_version" [:ref :ahs/SchemaVersion]]
   ["harness" [:ref :ahs/HarnessId]]
   ["verification" {:optional true} [:ref :ahs/VerificationOverride]]
   ["notes" {:optional true} [:ref :ahs/Text]]])

(defn harness-doc-map
  "Closed harness leaf document schema composing `harness-header-entries` with domain entries."
  [opts extra-entries]
  (into [:map (merge {:closed true} opts)]
        (concat harness-header-entries extra-entries)))

(def definitions
  "Shared primitive and record Malli schemas exported in `common.schema.json`."
  {:ahs/SchemaVersion [:= 1]
   :ahs/HarnessId [:re {:error/message "must be a lowercase kebab-case harness id"}
                   #"^[a-z0-9]+(-[a-z0-9]+)*$"]
   :ahs/CanonicalId [:re {:error/message "must be a dot-delimited lowercase snake_case id"}
                     #"^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)*$"]
   :ahs/SnakeId [:re {:error/message "must be lowercase snake_case"}
                 #"^[a-z][a-z0-9_]*$"]
   :ahs/TraitId [:re {:error/message "must match trait:<snake_id>"}
                 #"^trait:[a-z][a-z0-9_]*$"]
   :ahs/EventId [:ref :ahs/CanonicalId]
   :ahs/ToolClassId [:re #"^tool\.[a-z][a-z0-9_]*$"]
   :ahs/ScopeId [:re #"^scope\.[a-z][a-z0-9_]*$"]
   :ahs/ArtifactId [:re #"^artifact\.[a-z][a-z0-9_]*$"]
   :ahs/PluginSurfaceId [:re #"^plugin\.[a-z][a-z0-9_]*$"]
   :ahs/PackagingId [:re #"^packaging\.[a-z][a-z0-9_]*$"]
   :ahs/PermId [:re #"^perm\.[a-z][a-z0-9_]*$"]
   :ahs/SandboxId [:re #"^sandbox\.[a-z][a-z0-9_]*$"]
   :ahs/EnforcementId [:re #"^(perm|sandbox)\.[a-z][a-z0-9_]*$"]
   :ahs/TelemetryId [:re #"^telemetry\.[a-z][a-z0-9_]*$"]
   :ahs/SignalId [:re #"^signal\.[a-z][a-z0-9_]*$"]
   :ahs/UiId [:re #"^ui\.[a-z][a-z0-9_]*$"]
   :ahs/TranscriptElementId [:re #"^transcript\.[a-z][a-z0-9_]*$"]
   :ahs/SourceId [:re {:json-schema/description "Namespaced key into citena/sources.yaml."}
                  #"^(claude-code|antigravity-cli|opencode|codex|grok-build|shared)/[a-z0-9][a-z0-9._-]*(/[a-z0-9][a-z0-9._-]*)*$"]
   :ahs/Iso8601 [:re {:json-schema/anyOf [{:format "date"} {:format "date-time"}]}
                 #"^\d{4}-\d{2}-\d{2}(?:T\d{2}:\d{2}:\d{2}(?:\.\d+)?(?:Z|[+-]\d{2}:\d{2}))?$"]
   :ahs/Uri [:re {:json-schema/format "uri"}
             #"^https?://\S+$"]
   :ahs/Version [:re #"^v?\d+(\.\d+)*([-+][0-9A-Za-z.-]+)?$"]
   :ahs/Text [:string {:min 1}]
   :ahs/NonEmptyStrings (unique-vec {:min 1} [:ref :ahs/Text])
   :ahs/Platform [:enum "macos" "linux" "windows"]
   :ahs/HookMode [:enum {:json-schema/description "Canonical hook check enforcement mode."}
                  "off" "remind" "review" "block"]
   :ahs/VerificationStatus [:enum {:json-schema/description "citena's canonical 4-state claim status."}
                            "verified" "partial" "unverified" "unsupported"]
   :ahs/Stability [:enum "stable" "experimental" "deprecated" "removed"]
   :ahs/FeatureFlag [:re #"^\S+$"]
   :ahs/DomainSlug [:enum "tools" "lifecycle" "discovery" "plugins" "permissions-sandbox" "observability"]
   :ahs/ExperimentTier [:enum {:json-schema/description "zero_llm probes never start a model turn; single_turn_llm probes require explicit opt-in."}
                        "zero_llm" "single_turn_llm"]
   :ahs/CanaryTarget [:re {:json-schema/description "Registry claim address: harness leaf path plus dot-delimited YAML key path."}
                      #"^harnesses/[a-z0-9-]+/[a-z-]+\.yaml#\S+$"]

   :ahs/ReleaseRange
   (closed-map {:min-properties 1
                :json-schema/description "Mirrors citena.ReleaseRange."}
               [["since" {:optional true} [:ref :ahs/Text]]
                ["changed_in" {:optional true} [:ref :ahs/Text]]
                ["differs_in" {:optional true} [:ref :ahs/Text]]
                ["fails_in" {:optional true} [:ref :ahs/Text]]])

   :ahs/NavLink
   (closed-map {:json-schema/description "Human navigation pointer; distinct from citena/sources.yaml witnesses."}
               [["label" [:ref :ahs/Text]]
                ["url" [:ref :ahs/Uri]]
                ["kind" [:enum "homepage" "official_docs" "source_code" "changelog" "upstream_oracle"]]])

   :ahs/Gap
   (closed-map [["code" [:ref :ahs/SnakeId]]
                ["severity" [:enum "blocking" "degraded" "informational"]]
                ["summary" [:ref :ahs/Text]]
                ["workaround" {:optional true} [:ref :ahs/Text]]])

   :ahs/Gaps
   [:vector {:min 1} [:ref :ahs/Gap]]

   :ahs/Citation
   [:map {:json-schema/description "Claim-level citation; pass 2 validates the full shape against citena's citations.schema.json."}
    ["source_id" [:ref :ahs/SourceId]]
    ["mode" [:enum "transclude" "cite" "diverge" "absence"]]]

   :ahs/Citations
   [:vector {:min 1} [:ref :ahs/Citation]]

   :ahs/VerificationOverride
   (closed-map {:min-properties 1
                :json-schema/description "Per-domain provenance overriding harness meta.yaml."}
               [["verified_local_version" {:optional true} [:maybe [:ref :ahs/Version]]]
                ["verified_docs_version" {:optional true} [:ref :ahs/Version]]
                ["verified_at" {:optional true} [:ref :ahs/Iso8601]]
                ["source_ids" {:optional true} (unique-vec {:min 1} [:ref :ahs/SourceId])]])

   :ahs/Claim
   (claim-map {:json-schema/description "Evidence-bearing record."} [])

   :ahs/Definition
   (closed-map {:json-schema/description "Canonical vocabulary entry."}
               [["description" [:ref :ahs/Text]]])

   :ahs/Definitions
   (map-of {:min 1} [:ref :ahs/SnakeId] [:ref :ahs/Definition])

   :ahs/HarnessHeader
   (closed-map {:json-schema/description "Envelope shared by every harnesses/<harness>/<domain>.yaml."}
               harness-header-entries)})
