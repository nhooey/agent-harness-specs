#!/usr/bin/env bb
(require '[cheshire.core :as json]
         '[clojure.string :as str])

(let [out-file (or (System/getenv "HOOK_LOG_FILE") "hook-events.jsonl")
      raw (str/trim (slurp *in*))
      line (if (str/blank? raw)
             "{}"
             (try
               (json/generate-string (json/parse-string raw))
               (catch Exception _
                 (json/generate-string {"_raw" raw}))))]
  (spit out-file (str line "\n") :append true)
  (println "{}"))
