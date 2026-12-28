import fs from "node:fs";

function appendEvent(ev) {
  const out = process.env.HOOK_LOG_FILE;
  if (out) {
    fs.appendFileSync(out, JSON.stringify(ev) + "\n");
  }
}

export default {
  id: "hook-crash-fail-policy-probe",
  async setup(ctx) {
    ctx.tool.hook("execute.before", async (ev) => {
      appendEvent({
        hook: "tool.execute.before",
        tool: ev.tool,
        probeCrashed: true,
      });
      throw new Error("uncaught hook crash");
    });
  },
};
