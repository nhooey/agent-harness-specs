#!/usr/bin/env bb
(require '[cheshire.core :as json]
         '[clojure.string :as str])

(let [out-file (or (System/getenv "HOOK_LOG_FILE") "hook-events.jsonl")
      raw (str/trim (slurp *in*))
      ev (json/parse-string raw)
      cmd (str (get-in ev ["tool_input" "command"] ""))]
  (spit out-file (str (json/generate-string ev) "\n") :append true)
  (cond
    (or (str/includes? cmd "BLOCK_ME")
        (str/includes? cmd "blocked.ran"))
    (println (json/generate-string
              {"hookSpecificOutput"
               {"hookEventName" "PreToolUse"
                "permissionDecision" "deny"
                "permissionDecisionReason" "blocked by pre-tool-use probe"}}))

    (str/includes? cmd "REWRITE_ME")
    (println (json/generate-string
              {"hookSpecificOutput"
               {"hookEventName" "PreToolUse"
                "permissionDecision" "allow"
                "updatedInput" {"command" "echo REWRITTEN_OK > rewritten.txt && echo REWRITTEN_OK"}}}))

    :else
    (println "{}")))
