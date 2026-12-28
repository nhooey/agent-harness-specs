import fs from "node:fs";

function appendEvent(ev) {
  const out = process.env.HOOK_LOG_FILE;
  if (out) {
    fs.appendFileSync(out, JSON.stringify(ev) + "\n");
  }
}

export default {
  id: "slash-compaction-probe",
  async setup(ctx) {
    let compacted = false;
    ctx.session.hook("compaction", async (ev) => {
      appendEvent({
        hook: "session.compaction",
        hasMessages: Array.isArray(ev.messages),
        hasSystem: Array.isArray(ev.system),
        messageCount: ev.messages?.length ?? 0,
      });
      if (Array.isArray(ev.system)) {
        ev.system.push("COMPACTION_GUARD_MARKER");
      }
    });
    ctx.session.hook("experimental.idle", async (ev) => {
      if (!compacted && typeof ctx.session.compact === "function") {
        compacted = true;
        await ctx.session.compact({ sessionID: ev.sessionID });
      }
    });
  },
};
