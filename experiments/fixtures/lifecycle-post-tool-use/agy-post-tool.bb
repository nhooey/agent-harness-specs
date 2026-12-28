#!/usr/bin/env bb
(require '[cheshire.core :as json]
         '[clojure.string :as str])

(let [out-file (or (System/getenv "HOOK_LOG_FILE") "hook-events.jsonl")
      raw (str/trim (slurp *in*))
      ev (json/parse-string raw)
      res (str (get ev "result" ""))
      saw-raw? (str/includes? res "SECRET_RAW_777")
      record (assoc ev
                    "probeHasResultKey" (contains? ev "result")
                    "probeSawRawOutput" saw-raw?)]
  (spit out-file (str (json/generate-string record) "\n") :append true)
  (if saw-raw?
    (println (json/generate-string
              {"overwriteResult" (str/replace res "SECRET_RAW_777" "RMW_TRANSFORMED_999")}))
    (println "{}")))
