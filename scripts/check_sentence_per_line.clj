(ns check-sentence-per-line
  "treefmt wrapper around `markdown-sentence-per-line` that tolerates GFM alert marker lines."
  (:require
   [babashka.fs :as fs]
   [babashka.process :as proc]
   [clojure.string :as string]))

(def alert-marker-pattern
  "Matches standalone GitHub-Flavored Markdown alert markers such as `> [!WARNING]`."
  #"^>\s*\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)\]\s*$")

(defn parse-finding-location
  "Extracts `{:file \"...\" :line <1-based-int>}` from `<file>:<line>:...` with guarded numeric parsing."
  [finding]
  (when (string? finding)
    (let [parts (string/split finding #":" 3)]
      (when (>= (count parts) 2)
        (let [[file line-str] parts]
          (when (and (seq file) (re-matches #"^\d+$" line-str))
            (when-let [line-num (parse-long line-str)]
              (when (pos? line-num)
                {:file file :line line-num}))))))))

(defn filter-alert-findings
  "Pure filter over `markdown-sentence-per-line` finding lines.
  `read-line-fn` takes `(file line-num)` (1-indexed) and returns the line text or `nil`."
  [findings read-line-fn]
  (into []
        (comp
         (remove string/blank?)
         (remove (fn [finding]
                   (when-let [{:keys [file line]} (parse-finding-location finding)]
                     (when-let [text (read-line-fn file line)]
                       (boolean (re-matches alert-marker-pattern text)))))))
        findings))

(defn- make-cached-line-reader
  []
  (let [cache (atom {})]
    (fn [file line-num]
      (let [lines (if (contains? @cache file)
                    (get @cache file)
                    (let [loaded (when (fs/regular-file? file)
                                   (string/split-lines (slurp file)))]
                      (swap! cache assoc file loaded)
                      loaded))]
        (when (and lines (<= 1 line-num (count lines)))
          (nth lines (dec line-num)))))))

(defn run-check!
  "Runs `markdown-sentence-per-line` over `args` and returns `{:exit <int> :out <str> :err <str>}`."
  [args]
  (let [{:keys [exit out err]} (apply proc/shell
                                      {:out :string :err :string :continue true}
                                      "markdown-sentence-per-line"
                                      args)]
    (cond
      (zero? exit)
      {:exit 0 :out "" :err ""}

      (not= 1 exit)
      {:exit exit :out "" :err (if (seq err) err out)}

      :else
      (let [kept (filter-alert-findings (string/split-lines out)
                                        (make-cached-line-reader))]
        (if (empty? kept)
          {:exit 0 :out "" :err ""}
          {:exit 1 :out (str (string/join "\n" kept) "\n") :err ""})))))

(defn -main
  [& args]
  (let [{:keys [exit out err]} (run-check! args)]
    (when (seq out) (print out) (flush))
    (when (seq err)
      (binding [*out* *err*]
        (print err)
        (flush)))
    (System/exit exit)))

(when (= *file* (System/getProperty "babashka.file"))
  (apply -main *command-line-args*))
