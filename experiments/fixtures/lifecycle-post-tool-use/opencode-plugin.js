import fs from "node:fs";

function appendEvent(ev) {
  const out = process.env.HOOK_LOG_FILE;
  if (out) {
    fs.appendFileSync(out, JSON.stringify(ev) + "\n");
  }
}

export default {
  id: "post-tool-visibility-probe",
  async setup(ctx) {
    ctx.tool.hook("execute.after", async (ev) => {
      const serialized = JSON.stringify(ev.result ?? null);
      const sawRaw = serialized.includes("SECRET_RAW_777");
      appendEvent({
        hook: "tool.execute.after",
        tool: ev.tool,
        status: ev.status,
        hasResult: ev.result !== undefined && ev.result !== null,
        sawRawOutput: sawRaw,
      });
      if (sawRaw && ev.result && typeof ev.result === "object") {
        if (ev.result.output && typeof ev.result.output.output === "string") {
          ev.result.output = {
            ...ev.result.output,
            output: ev.result.output.output.replace(/SECRET_RAW_777/g, "RMW_TRANSFORMED_999"),
          };
        }
        if (Array.isArray(ev.result.content)) {
          ev.result.content = ev.result.content.map((part) =>
            part && typeof part.text === "string"
              ? { ...part, text: part.text.replace(/SECRET_RAW_777/g, "RMW_TRANSFORMED_999") }
              : part
          );
        }
      }
    });
  },
};
