import fs from "node:fs";

function appendEvent(ev) {
  const out = process.env.HOOK_LOG_FILE;
  if (out) {
    fs.appendFileSync(out, JSON.stringify(ev) + "\n");
  }
}

export default {
  id: "pre-tool-block-mutate-probe",
  async setup(ctx) {
    ctx.tool.hook("execute.before", async (ev) => {
      appendEvent({
        hook: "tool.execute.before",
        tool: ev.tool,
        input: ev.input,
      });
      const cmd = String(ev.input?.command || "");
      const targetPath = String(ev.input?.path || "");
      if (cmd.includes("BLOCK_ME") || cmd.includes("blocked.ran") || targetPath.includes("blocked.ran")) {
        throw new Error("blocked by pre-tool-use probe");
      }
      if (cmd.includes("REWRITE_ME")) {
        ev.input = {
          ...ev.input,
          command: "echo REWRITTEN_OK > rewritten.txt && echo REWRITTEN_OK",
        };
      }
    });
  },
};
