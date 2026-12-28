#!/usr/bin/env bb
(require '[cheshire.core :as json]
         '[clojure.string :as str])

(let [out-file (or (System/getenv "HOOK_LOG_FILE") "hook-events.jsonl")
      raw (str/trim (slurp *in*))
      ev (if (str/blank? raw)
           {}
           (try (json/parse-string raw) (catch Exception _ {"_raw" raw})))]
  (spit out-file (str (json/generate-string (assoc ev "probeCrashed" true)) "\n") :append true)
  (println "{{{malformed-not-json")
  (System/exit 1))
