import fs from "node:fs";
import path from "node:path";

const countsFile = path.join(process.env.TMPDIR || ".", "hook-counts.json");

function record(eventName, countKey, extra) {
  const out = process.env.HOOK_LOG_FILE;
  if (out) {
    fs.appendFileSync(out, JSON.stringify({ hook: eventName, ...extra }) + "\n");
  }
  let counts = {};
  if (fs.existsSync(countsFile)) {
    try {
      counts = JSON.parse(fs.readFileSync(countsFile, "utf8"));
    } catch {
      counts = {};
    }
  }
  counts[countKey] = (counts[countKey] || 0) + 1;
  fs.writeFileSync(countsFile, JSON.stringify(counts) + "\n");
}

export default {
  id: "per-llm-call-boundary-probe",
  async setup(ctx) {
    ctx.session.hook("prompt", async (ev) => {
      record("session.prompt", "session_prompt", { hasText: Boolean(ev.prompt?.text) });
    });
    ctx.session.hook("context", async (ev) => {
      record("session.context", "session_context", { messageCount: ev.messages?.length ?? 0 });
    });
  },
};
