## Timeouts and failure behavior

Every hook handler is bounded by its `timeout` (default `30` seconds). Antigravity treats policy decisions and execution failures differently:

*   **Policy decisions (exit `0`)**: To block a tool call in `PreToolUse`, stop a turn in `PreInvocation` or `PostInvocation`, or keep the loop running in `Stop`, your hook must exit with code `0` and write valid JSON to `stdout`.
*   **Execution failures (fail open)**: For user and workspace `hooks.json` hooks across all event types (including `PreToolUse`), execution failures are logged and ignored so the agent continues as if the hook produced no output. Execution failures include a missing or non-executable binary, a non-zero exit code, a timeout, invalid JSON output, or an unrecognized `decision` string in `PreToolUse`.

Safety gates must exit 0 with a deny decision

Because user and workspace `PreToolUse` hooks fail open on execution errors, a crashing or timed-out script doesn’t block the tool call. If your hook enforces a safety gate, wrap it so internal errors or missing dependencies still exit `0` and print `{"decision": "deny", "reason": "..."}` to `stdout`. Organization-required `PreToolUse` hooks configured by enterprise administrators remain fail-closed.