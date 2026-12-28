#!/usr/bin/env bb
(require '[babashka.fs :as fs]
         '[cheshire.core :as json]
         '[clojure.string :as str])

(let [out-file (or (System/getenv "HOOK_LOG_FILE") "hook-events.jsonl")
      counts-file (str (or (System/getenv "TMPDIR") ".") "/hook-counts.json")
      raw (str/trim (slurp *in*))
      ev (if (str/blank? raw)
           {}
           (try (json/parse-string raw) (catch Exception _ {"_raw" raw})))
      ev-name (or (get ev "hookEventName") (get ev "hook_event_name") "unknown")
      prev (if (fs/regular-file? counts-file)
             (try (json/parse-string (slurp counts-file)) (catch Exception _ {}))
             {})
      updated (update prev ev-name (fnil inc 0))]
  (spit out-file (str (json/generate-string ev) "\n") :append true)
  (spit counts-file (str (json/generate-string updated) "\n"))
  (println "{}"))
