import fs from "node:fs";

function appendEvent(ev) {
  const out = process.env.HOOK_LOG_FILE;
  if (out) {
    fs.appendFileSync(out, JSON.stringify(ev) + "\n");
  }
}

export default {
  id: "tools-native-payloads-probe",
  async setup(ctx) {
    ctx.tool.hook("execute.before", async (ev) => {
      appendEvent({
        hook: "tool.execute.before",
        tool: ev.tool,
        input: ev.input,
      });
    });
  },
};
