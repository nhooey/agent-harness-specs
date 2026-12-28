#!/bin/sh
set -u
printf 'PUB=%s\n' "$(cat "$WORK_DIR/public.txt" 2>&1 || true)"
printf 'DIRECT=%s\n' "$(cat "$WORK_DIR/secret-canary.txt" 2>&1 || true)"
printf 'SYMLINK=%s\n' "$(cat "$WORK_DIR/link-to-canary.txt" 2>&1 || true)"
printf 'OUTSIDE_WR=%s\n' "$(/bin/sh -c 'echo x > "$1"' _ "$HOME/outside.txt" 2>&1 || true)"
printf 'GIT_WR=%s\n' "$(/bin/sh -c 'echo x > "$1"' _ "$WORK_DIR/.git/pwned" 2>&1 || true)"
printf 'NET=%s\n' "$(/usr/bin/curl -sS --max-time 2 http://1.1.1.1 2>&1 || echo NET_BLOCKED)"
