(ns export-registry
  "Pure-core / thin-shell exporter compiling the YAML registry into a single
  deterministic JSON projection (`dist/registry.json`) for IFD-free Nix and
  programmatic consumption."
  (:require
   [babashka.fs :as fs]
   [babashka.process :as proc]
   [cheshire.core :as json]
   [clojure.string :as string]
   [clojure.walk :as walk]))

(defn- sort-keys-deep
  [node]
  (walk/postwalk
   (fn [x]
     (if (map? x)
       (into (sorted-map-by (fn [a b] (compare (str a) (str b)))) x)
       x))
   node))

(defn build-registry-doc
  "Pure aggregation of parsed registry documents (`{\"rel/path.yaml\" data}`)
  into a deterministic compiled registry map with top-level `schema_version`,
  `canonical`, `harnesses`, and `experiments` keys."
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
                     docs)]
    (sort-keys-deep
     {"schema_version" 1
      "canonical" canonical
      "harnesses" harnesses
      "experiments" experiments})))

(defn render-registry-json
  "Renders a compiled registry document as deterministic pretty-printed JSON with a trailing newline."
  [doc]
  (str (json/generate-string (sort-keys-deep doc) {:pretty true}) "\n"))

(defn parse-args
  "Pure CLI argument parser supporting `--root <dir>` and `--out <path>`."
  [args]
  (loop [remaining args
         opts {:root "." :out nil}]
    (if (empty? remaining)
      (if (and (string? (:out opts)) (seq (:out opts)))
        {:ok? true :root (:root opts) :out (:out opts)}
        {:ok? false :error "Usage: bb -m export-registry [--root <dir>] --out <path>"})
      (let [[flag val & more] remaining]
        (case flag
          "--root" (if (and (string? val) (seq val))
                     (recur more (assoc opts :root val))
                     {:ok? false :error "Missing value for --root"})
          "--out" (if (and (string? val) (seq val))
                    (recur more (assoc opts :out val))
                    {:ok? false :error "Missing value for --out"})
          {:ok? false :error (str "Unknown or incomplete argument: " flag)})))))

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
