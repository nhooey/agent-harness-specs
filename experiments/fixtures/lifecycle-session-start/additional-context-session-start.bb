#!/usr/bin/env bb
(require '[cheshire.core :as json]
         '[clojure.string :as str])

(let [out-file (or (System/getenv "HOOK_LOG_FILE") "hook-events.jsonl")
      raw (str/trim (slurp *in*))
      ev (json/parse-string raw)]
  (spit out-file (str (json/generate-string ev) "\n") :append true)
  (println (json/generate-string
            {"hookSpecificOutput"
             {"hookEventName" "SessionStart"
              "additionalContext" "SESSION_MARKER_ALPHA"}})))
