(ns ledger
  "Pure-core assertion evaluation, UTF-8 artifact hashing, privacy scrubbing,
  release-range gating, and deterministic YAML 1.2 observation ledger merges."
  (:require
   [clojure.string :as string])
  (:import
   [java.nio.charset StandardCharsets]
   [java.security MessageDigest]))

(defn sha256-utf8
  "Computes `sha256:<lowercase-hex>` over UTF-8 bytes of `text` with normalized LF newlines."
  [text]
  (let [normalized (-> (str text)
                       (string/replace "\r\n" "\n")
                       (string/replace "\r" "\n"))
        digest (doto (MessageDigest/getInstance "SHA-256")
                 (.update (.getBytes normalized StandardCharsets/UTF_8)))]
    (str "sha256:"
         (apply str (map #(format "%02x" (bit-and % 0xff)) (.digest digest))))))

(defn scrub-text
  "Scrubs temporary directories, home paths, and ISO-8601 timestamps from captured
  probe artifacts so committed `results.yaml` digests and reasons uphold `citena.privacy`."
  ([text] (scrub-text text nil))
  ([text tmp-root]
   (let [s (str text)
         s (if (and tmp-root (not (string/blank? tmp-root)))
             (string/replace s tmp-root "$TMP_ROOT")
             s)]
     (-> s
         (string/replace #"/Users/[A-Za-z0-9._-]+" (string/re-quote-replacement "$HOME"))
         (string/replace #"/home/[A-Za-z0-9._-]+" (string/re-quote-replacement "$HOME"))
         (string/replace #"\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?(?:Z|[+-]\d{2}:\d{2})"
                         "<TIMESTAMP>")))))

(defn parse-version
  "Parses a leading numeric dotted version (for example `v2.1.352` or `0.179.0-beta.1`)
  into a vector of longs, or returns `nil` when unparseable."
  [v]
  (when (string? v)
    (when-let [[_ core] (re-find #"v?(\d+(?:\.\d+)*)" v)]
      (mapv parse-long (string/split core #"\.")))))

(defn compare-versions
  "Compares two parsed version vectors lexicographically, zero-padding shorter vectors."
  [a b]
  (let [len (max (count a) (count b))]
    (loop [i 0]
      (if (= i len)
        0
        (let [va (nth a i 0)
              vb (nth b i 0)
              c (compare va vb)]
          (if (zero? c) (recur (inc i)) c))))))

(defn version-in-range?
  "Checks whether `harness-version` falls within `release-range` (`since`, `changed_in`, `differs_in`, `fails_in`).
  Returns `{:applicable? true}` or `{:applicable? false :reason \"version_out_of_range: ...\"}`."
  [harness-version release-range]
  (if (or (nil? release-range) (empty? release-range))
    {:applicable? true}
    (let [hv (parse-version harness-version)
          since (parse-version (get release-range "since"))
          changed-in (parse-version (get release-range "changed_in"))]
      (cond
        (nil? hv)
        {:applicable? false
         :reason (str "version_out_of_range: unparseable harness version " (pr-str harness-version))}

        (and since (neg? (compare-versions hv since)))
        {:applicable? false
         :reason (str "version_out_of_range: " harness-version " < since " (get release-range "since"))}

        (and changed-in (not (neg? (compare-versions hv changed-in))))
        {:applicable? false
         :reason (str "version_out_of_range: " harness-version " >= changed_in " (get release-range "changed_in"))}

        :else
        {:applicable? true}))))

(defn- lookup-dot-path
  [data path]
  (let [segments (remove string/blank? (string/split (str path) #"\."))]
    (reduce (fn [acc seg]
              (cond
                (map? acc) (get acc seg)
                (and (sequential? acc) (re-matches #"\d+" seg))
                (nth acc (parse-long seg) nil)
                :else nil))
            data
            segments)))

(defn evaluate-assertion
  "Evaluates a single declarative assertion map against captured `observations`
  (`{:files {path {:exists? bool :data any}} :panes {name string} :hooks [map] :sqlite {query any}}`).
  Returns `{:id string :status (:confirmed|:changed|:inconclusive) :reason string?}`."
  [assertion harness-version observations]
  (let [aid (get assertion "id")
        kind (get assertion "kind")
        target (get assertion "target")
        expect (get assertion "expect")
        range-check (version-in-range? harness-version (get assertion "release_range"))]
    (if-not (:applicable? range-check)
      {:id aid :status :inconclusive :reason (:reason range-check)}
      (case kind
        "file_exists"
        (let [actual (boolean (get-in observations [:files target :exists?]))]
          (if (= actual (boolean expect))
            {:id aid :status :confirmed}
            {:id aid :status :changed
             :reason (str aid ": expected file_exists(" target ")=" (boolean expect) ", got " actual)}))

        ("json_path" "yaml_path")
        (let [[file-part path-part] (string/split target #"#" 2)
              doc (get-in observations [:files file-part :data])]
          (if (nil? doc)
            {:id aid :status :inconclusive
             :reason (str aid ": missing parsed document for " file-part)}
            (let [actual (if (seq path-part) (lookup-dot-path doc path-part) doc)]
              (if (= actual expect)
                {:id aid :status :confirmed}
                {:id aid :status :changed
                 :reason (str aid ": expected " target "=" (pr-str expect) ", got " (pr-str actual))}))))

        "pane_regex"
        (let [pane-text (get-in observations [:panes target])]
          (if (nil? pane-text)
            {:id aid :status :inconclusive
             :reason (str aid ": missing captured pane " target)}
            (if (re-find (re-pattern (str expect)) pane-text)
              {:id aid :status :confirmed}
              {:id aid :status :changed
               :reason (str aid ": pane " target " did not match /" expect "/")})))

        "hook_event_log"
        (let [events (get observations :hooks)]
          (if (nil? events)
            {:id aid :status :inconclusive
             :reason (str aid ": hook event log not captured")}
            (let [matched? (boolean (some #(= (lookup-dot-path % target) expect) events))]
              (if matched?
                {:id aid :status :confirmed}
                {:id aid :status :changed
                 :reason (str aid ": no hook event matched " target "=" (pr-str expect))}))))

        "sqlite_query"
        (let [actual (get-in observations [:sqlite target])]
          (if (nil? actual)
            {:id aid :status :inconclusive
             :reason (str aid ": sqlite query result missing for " target)}
            (if (= actual expect)
              {:id aid :status :confirmed}
              {:id aid :status :changed
               :reason (str aid ": sqlite query " target " expected " (pr-str expect) ", got " (pr-str actual))})))

        {:id aid :status :inconclusive
         :reason (str aid ": unsupported assertion kind " (pr-str kind))}))))

(defn evaluate-experiment
  "Evaluates all applicable assertions for `harness` at `harness-version`.
  Returns `{:outcome (\"confirmed\"|\"changed\"|\"inconclusive\") :reasons [{\"audience\" \"maintainer\" \"text\" ...}] :results [...]}`."
  [spec harness harness-version observations]
  (let [applicable (filter (fn [a]
                             (let [hs (get a "harnesses")]
                               (or (empty? hs) (some #{harness} hs))))
                           (get spec "assertions"))]
    (if (empty? applicable)
      {:outcome "inconclusive"
       :reasons [{"audience" "maintainer"
                  "text" (str "no assertions applicable to harness " harness)}]
       :results []}
      (let [results (mapv #(evaluate-assertion % harness-version observations) applicable)
            statuses (set (map :status results))
            outcome (cond
                      (contains? statuses :changed) "changed"
                      (contains? statuses :inconclusive) "inconclusive"
                      :else "confirmed")
            reasons (->> results
                         (keep :reason)
                         (mapv (fn [txt] {"audience" "maintainer" "text" txt})))]
        {:outcome outcome
         :reasons reasons
         :results results}))))

(defn merge-ledger-entry
  "Upserts `new-entry` into `existing-ledger` keyed by `(harness, harness_version, canary_target)`
  and returns a deterministically ordered `citena` observation ledger map."
  [existing-ledger {:keys [ledger-id description]} new-entry]
  (let [entry-key (fn [e]
                    [(get-in e ["details" "harness"] "")
                     (get-in e ["details" "harness_version"] "")
                     (get-in e ["details" "canary_target"] "")])
        existing-entries (vec (or (get existing-ledger "entries") []))
        new-k (entry-key new-entry)
        kept (remove #(= (entry-key %) new-k) existing-entries)
        merged (vec (sort-by entry-key (conj kept new-entry)))]
    (cond-> {"schema_version" 1}
      (or (get existing-ledger "ledger_id") ledger-id)
      (assoc "ledger_id" (or (get existing-ledger "ledger_id") ledger-id))

      (or (get existing-ledger "description") description)
      (assoc "description" (or (get existing-ledger "description") description))

      true
      (assoc "entries" merged))))

(defn outcomes->exit-code
  "Maps a sequence of outcome strings to the runner exit contract:
  0 when all confirmed, 1 when any changed (canary tripped), 2 when any inconclusive."
  [outcomes]
  (let [s (set outcomes)]
    (cond
      (contains? s "changed") 1
      (or (empty? s) (contains? s "inconclusive")) 2
      :else 0)))
