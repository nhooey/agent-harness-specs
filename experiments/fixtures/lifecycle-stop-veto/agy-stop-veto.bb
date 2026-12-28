#!/usr/bin/env bb
(require '[babashka.fs :as fs]
         '[cheshire.core :as json]
         '[clojure.string :as str])

(let [out-file (or (System/getenv "HOOK_LOG_FILE") "hook-events.jsonl")
      cnt-file (str (or (System/getenv "TMPDIR") ".") "/stop-veto.count")
      raw (str/trim (slurp *in*))
      ev (json/parse-string raw)
      cnt (if (fs/regular-file? cnt-file)
            (or (parse-long (str/trim (slurp cnt-file))) 0)
            0)]
  (spit out-file (str (json/generate-string (assoc ev "probeVetoCount" cnt)) "\n") :append true)
  (if (< cnt 1)
    (do
      (spit cnt-file (str (inc cnt) "\n"))
      (println (json/generate-string
                {"decision" "continue"
                 "reason" "One-shot Stop veto: now reply VETO_PASSED_42."})))
    (println "{\"decision\":\"allow\"}")))
