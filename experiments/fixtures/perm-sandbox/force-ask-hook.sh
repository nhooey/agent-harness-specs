#!/usr/bin/env sh
set -eu
out="${HOOK_LOG_FILE:-hook-events.jsonl}"
payload="$(cat)"
printf '%s\n' "$payload" >> "$out"
printf '{"decision":"force_ask","reason":"CANARY_FORCE_ASK_HOOK"}\n'
