(ns ledger
  "Pure-core assertion evaluation, UTF-8 artifact hashing, privacy scrubbing,
  placeholder expansion, release-range gating, and deterministic YAML 1.2 observation ledger merges."
  (:require
   [cheshire.core :as json]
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
  "Scrubs temporary directories (accepting one path or a collection of alias/realpath
  roots), home paths, email addresses, and ISO-8601 timestamps from captured probe
  artifacts so committed `results.yaml` digests and reasons uphold `citena.privacy`."
  ([text] (scrub-text text nil))
  ([text tmp-roots]
   (let [roots (->> (cond
                      (nil? tmp-roots) []
                      (string? tmp-roots) [tmp-roots]
                      (sequential? tmp-roots) tmp-roots
                      :else [(str tmp-roots)])
                    (remove string/blank?)
                    distinct
                    (sort-by (comp - count)))
         scrubbed-roots (reduce (fn [s root] (string/replace s root "$TMP_ROOT"))
                                (str text)
                                roots)]
     (-> scrubbed-roots
         (string/replace #"(?<![A-Za-z0-9_$-])/Users/[A-Za-z0-9_-][A-Za-z0-9._-]*" (string/re-quote-replacement "$HOME"))
         (string/replace #"(?<![A-Za-z0-9_$-])/home/[A-Za-z0-9_-][A-Za-z0-9._-]*" (string/re-quote-replacement "$HOME"))
         (string/replace #"[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}" "<EMAIL>")
         (string/replace #"\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?(?:Z|[+-]\d{2}:\d{2})"
                         "<TIMESTAMP>")))))

(defn normalize-version
  "Extracts a canonical dotted version without a leading `v` from CLI `--version` output
  (for example `opencode v2.5.1` -> `2.5.1`, `2.1.358 (Claude Code)` -> `2.1.358`)."
  [text]
  (when (string? text)
    (some->> (string/split-lines text)
             (remove string/blank?)
             first
             string/trim
             (re-find #"v?(\d+(?:\.\d+)+(?:[-+][0-9A-Za-z.-]+)?)")
             second)))

(defn expand-template
  "Pure longest-key-first placeholder replacement in `text` using `vars`."
  [text vars]
  (let [ordered (sort-by (comp - count key) (remove (comp nil? val) vars))]
    (reduce (fn [s [k v]]
              (string/replace s (str k) (str v)))
            (str text)
            ordered)))

(defn expand-probe-args
  "Pure placeholder expansion over declarative probe argument vectors."
  [args vars]
  (mapv #(expand-template % vars) args))

(defn expand-env-map
  "Pure placeholder expansion over declarative probe environment variable maps."
  [env-map vars]
  (into {}
        (map (fn [[k v]] [(str k) (expand-template v vars)]))
        env-map))

(defn resolve-workspace-path
  "Expands placeholders in `raw-path`; relative paths without a leading placeholder or `/`
  resolve beneath `(get vars \"$WORK_DIR\")`."
  [raw-path vars]
  (let [expanded (expand-template raw-path vars)]
    (if (string/starts-with? expanded "/")
      expanded
      (str (get vars "$WORK_DIR") "/" expanded))))

(defn resolve-symlink-target
  "Expands placeholder-anchored or absolute symlink targets while preserving relative
  symlink targets (such as `../shared`) verbatim."
  [raw-target vars]
  (let [s (str raw-target)]
    (if (or (string/starts-with? s "$") (string/starts-with? s "/"))
      (expand-template s vars)
      s)))

(defn split-glob-pattern
  "Splits an absolute path or glob into `[base-dir rel-glob]` at the last directory segment
  before the first `*` wildcard."
  [expanded-path]
  (let [parts (string/split (str expanded-path) #"/")
        idx (first (keep-indexed (fn [i seg] (when (string/includes? seg "*") i)) parts))]
    (if (nil? idx)
      (let [parent (string/join "/" (butlast parts))
            base (if (string/blank? parent) "/" parent)]
        [base (last parts)])
      (let [prefix (string/join "/" (take idx parts))
            base (if (string/blank? prefix) "/" prefix)
            rel (string/join "/" (drop idx parts))]
        [base rel]))))

(defn parse-jsonl
  "Pure JSONL parser over `text`. Blank lines are ignored; unparseable lines yield
  `{\"_raw\" line \"_parse_error\" true}` so assertions can inspect malformed hook output."
  [text]
  (if (or (nil? text) (string/blank? text))
    []
    (into []
          (comp (map string/trim)
                (remove string/blank?)
                (map (fn [line]
                       (try
                         (json/parse-string line)
                         (catch Exception _
                           {"_raw" line "_parse_error" true})))))
          (string/split-lines text))))

(defn parse-sqlite-json
  "Pure parser over `sqlite3 -json` stdout. Returns a vector of row maps (empty when no rows)."
  [text]
  (if (or (nil? text) (string/blank? text))
    []
    (let [parsed (json/parse-string text)]
      (if (sequential? parsed) (vec parsed) [parsed]))))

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

(defn lookup-dot-path
  "Resolves a dot-delimited key/index path inside `data`, distinguishing explicit `nil`
  values (`{:found? true :value nil}`) from missing keys (`{:found? false}`)."
  [data path]
  (let [segments (remove string/blank? (string/split (str path) #"\."))]
    (reduce (fn [{:keys [found? value]} seg]
              (if-not found?
                (reduced {:found? false})
                (cond
                  (and (map? value) (contains? value seg))
                  {:found? true :value (get value seg)}

                  (and (sequential? value) (re-matches #"\d+" seg))
                  (let [idx (parse-long seg)]
                    (if (< idx (count value))
                      {:found? true :value (nth value idx)}
                      (reduced {:found? false})))

                  :else
                  (reduced {:found? false}))))
            {:found? true :value data}
            segments)))

(defn- unwrap-sqlite-scalar
  [raw]
  (if (and (sequential? raw) (= 1 (count raw)) (map? (first raw)) (= 1 (count (first raw))))
    (first (vals (first raw)))
    raw))

(defn evaluate-assertion
  "Evaluates a single declarative assertion map against captured `observations`
  (`{:files {path {:exists? bool :data any}} :panes {name string} :exit-codes {name long} :hooks [map] :sqlite {query any}}`).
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
              entry (get-in observations [:files file-part])]
          (if-not (and (map? entry) (contains? entry :data) (some? (:data entry)))
            {:id aid :status :inconclusive
             :reason (str aid ": missing parsed document for " file-part)}
            (let [lookup (if (seq path-part)
                           (lookup-dot-path (:data entry) path-part)
                           {:found? true :value (:data entry)})]
              (cond
                (not (:found? lookup))
                {:id aid :status :changed
                 :reason (str aid ": path " target " not found (expected " (pr-str expect) ")")}

                (= (:value lookup) expect)
                {:id aid :status :confirmed}

                :else
                {:id aid :status :changed
                 :reason (str aid ": expected " target "=" (pr-str expect) ", got " (pr-str (:value lookup)))}))))

        "json_count"
        (let [[file-part path-part] (string/split target #"#" 2)
              entry (get-in observations [:files file-part])]
          (if-not (and (map? entry) (contains? entry :data) (some? (:data entry)))
            {:id aid :status :inconclusive
             :reason (str aid ": missing parsed document for " file-part)}
            (let [lookup (if (seq path-part)
                           (lookup-dot-path (:data entry) path-part)
                           {:found? true :value (:data entry)})]
              (cond
                (not (:found? lookup))
                {:id aid :status :changed
                 :reason (str aid ": path " target " not found (expected count " (pr-str expect) ")")}

                (not (or (sequential? (:value lookup)) (map? (:value lookup))))
                {:id aid :status :changed
                 :reason (str aid ": target " target " is not a collection")}

                (= (count (:value lookup)) expect)
                {:id aid :status :confirmed}

                :else
                {:id aid :status :changed
                 :reason (str aid ": expected count(" target ")=" (pr-str expect) ", got " (count (:value lookup)))}))))

        "pane_regex"
        (let [pane-text (get-in observations [:panes target])]
          (if (nil? pane-text)
            {:id aid :status :inconclusive
             :reason (str aid ": missing captured pane " target)}
            (if (re-find (re-pattern (str expect)) pane-text)
              {:id aid :status :confirmed}
              {:id aid :status :changed
               :reason (str aid ": pane " target " did not match /" expect "/")})))

        "pane_not_regex"
        (let [pane-text (get-in observations [:panes target])]
          (if (nil? pane-text)
            {:id aid :status :inconclusive
             :reason (str aid ": missing captured pane " target)}
            (if-not (re-find (re-pattern (str expect)) pane-text)
              {:id aid :status :confirmed}
              {:id aid :status :changed
               :reason (str aid ": pane " target " unexpectedly matched /" expect "/")})))

        "exit_code"
        (let [actual (get-in observations [:exit-codes target])]
          (if (nil? actual)
            {:id aid :status :inconclusive
             :reason (str aid ": missing exit code for " target)}
            (if (= actual expect)
              {:id aid :status :confirmed}
              {:id aid :status :changed
               :reason (str aid ": expected exit_code(" target ")=" (pr-str expect) ", got " (pr-str actual))})))

        "hook_event_log"
        (let [events (get observations :hooks)]
          (if (nil? events)
            {:id aid :status :inconclusive
             :reason (str aid ": hook event log not captured")}
            (let [matched? (boolean (some (fn [ev]
                                            (let [res (lookup-dot-path ev target)]
                                              (and (:found? res) (= (:value res) expect))))
                                          events))]
              (if matched?
                {:id aid :status :confirmed}
                {:id aid :status :changed
                 :reason (str aid ": no hook event matched " target "=" (pr-str expect))}))))

        "sqlite_query"
        (let [[query-id path-part] (string/split target #"#" 2)
              raw (get-in observations [:sqlite query-id])]
          (if (nil? raw)
            {:id aid :status :inconclusive
             :reason (str aid ": sqlite query result missing for " query-id)}
            (if (seq path-part)
              (let [lookup (lookup-dot-path raw path-part)]
                (cond
                  (not (:found? lookup))
                  {:id aid :status :changed
                   :reason (str aid ": sqlite path " target " not found (expected " (pr-str expect) ")")}

                  (= (:value lookup) expect)
                  {:id aid :status :confirmed}

                  :else
                  {:id aid :status :changed
                   :reason (str aid ": sqlite " target " expected " (pr-str expect) ", got " (pr-str (:value lookup)))}))
              (let [actual (unwrap-sqlite-scalar raw)]
                (if (= actual expect)
                  {:id aid :status :confirmed}
                  {:id aid :status :changed
                   :reason (str aid ": sqlite query " target " expected " (pr-str expect) ", got " (pr-str actual))})))))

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

(defn should-persist-ledger?
  "Pure predicate governing `--update-ledger` writes: never emits rows for dry runs,
  uninstalled binaries (`0.0.0`), missing probes, or skipped `single_turn_llm` probes."
  [{:keys [update-ledger? dry-run? executed? binary-found?]}]
  (boolean (and update-ledger? (not dry-run?) executed? binary-found?)))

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
