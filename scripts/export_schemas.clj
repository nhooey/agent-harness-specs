(ns export-schemas
  "Thin CLI shell exporting offline Draft 2020-12 JSON Schemas from `schemas.core`."
  (:require
   [babashka.fs :as fs]
   [schemas.core :as schemas]))

(defn parse-args
  "Pure CLI argument parser supporting `--out <dir>`."
  [args]
  (loop [remaining args
         out-dir nil]
    (if (empty? remaining)
      (if (and (string? out-dir) (seq out-dir))
        {:ok? true :out-dir out-dir}
        {:ok? false :error "Usage: bb -m export-schemas --out <dir>"})
      (let [[flag val & more] remaining]
        (if (and (= flag "--out") (string? val) (seq val))
          (recur more val)
          {:ok? false :error (str "Unknown or incomplete argument: " flag)})))))

(defn- write-file-atomically!
  "Writes `content` to `dest` via a sibling temporary file and atomic rename."
  [dest content]
  (let [parent (fs/parent dest)
        tmp (fs/create-temp-file {:dir parent :prefix ".schema-" :suffix ".tmp"})]
    (try
      (spit (str tmp) content)
      (fs/move tmp dest {:replace-existing true :atomic-move true})
      (catch Throwable t
        (fs/delete-if-exists tmp)
        (throw t)))))

(defn write-schemas!
  "Atomically writes all exported Draft 2020-12 JSON Schemas into `out-dir`, returning the sorted vector of relative paths."
  [out-dir]
  (let [rendered (schemas/export-json-schemas)]
    (fs/create-dirs out-dir)
    (doseq [[rel-path content] rendered]
      (let [dest (fs/path out-dir rel-path)]
        (fs/create-dirs (fs/parent dest))
        (write-file-atomically! dest content)))
    (vec (keys rendered))))

(defn -main
  [& args]
  (let [{:keys [ok? out-dir error]} (parse-args args)]
    (if-not ok?
      (do
        (binding [*out* *err*]
          (println error))
        (System/exit 1))
      (let [written (write-schemas! out-dir)]
        (println (str "Exported " (count written) " Draft 2020-12 JSON Schemas to " out-dir))))))

(when (= *file* (System/getProperty "babashka.file"))
  (apply -main *command-line-args*))
