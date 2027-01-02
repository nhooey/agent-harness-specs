(ns export-schemas
  "Thin CLI shell exporting offline Draft 2020-12 JSON Schemas from `schemas.core`."
  (:require
   [babashka.cli :as cli]
   [babashka.fs :as fs]
   [schemas.core :as schemas]))

(def ^:private cli-spec
  {:out {:coerce :string
         :desc "Output directory for exported JSON Schemas"}})

(defn parse-args
  "Pure CLI argument parser supporting `--out <dir>`."
  [args]
  (try
    (let [{:keys [out]} (cli/parse-opts args {:spec cli-spec :restrict true})]
      (if (and (string? out) (seq out))
        {:ok? true :out-dir out}
        {:ok? false :error "Usage: bb -m export-schemas --out <dir>"}))
    (catch clojure.lang.ExceptionInfo e
      {:ok? false :error (ex-message e)})))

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
