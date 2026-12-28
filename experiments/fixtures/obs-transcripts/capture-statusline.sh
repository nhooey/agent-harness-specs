#!/usr/bin/env sh
set -eu
cat > "$TMP_ROOT/statusline-input.json"
printf 'CANARY_STATUSLINE_OK\n'
