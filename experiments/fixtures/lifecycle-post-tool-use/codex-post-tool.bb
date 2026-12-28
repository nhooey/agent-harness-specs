#!/usr/bin/env bb
(require '[cheshire.core :as json]
         '[clojure.string :as str])

(let [out-file (or (System/getenv "HOOK_LOG_FILE") "hook-events.jsonl")
      raw (str/trim (slurp *in*))
      ev (json/parse-string raw)
      res (str (get ev "tool_response" ""))
      saw-raw? (str/includes? res "SECRET_RAW_777")
      record (assoc ev
                    "probe_has_tool_response" (contains? ev "tool_response")
                    "probe_saw_raw_output" saw-raw?)]
  (spit out-file (str (json/generate-string record) "\n") :append true)
  (if saw-raw?
    (println (json/generate-string
              {"decision" "block"
               "reason" "RMW_TRANSFORMED_999"}))
    (println "{}")))
