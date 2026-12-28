#!/usr/bin/env sh
set -eu
out="${HOOK_LOG_FILE:-hook-events.jsonl}"
payload="$(cat)"
printf '%s\n' "$payload" >> "$out"
printf '{}\n'
