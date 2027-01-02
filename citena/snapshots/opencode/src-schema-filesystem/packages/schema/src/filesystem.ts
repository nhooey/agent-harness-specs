export * as FileSystem from "./filesystem.js"

import { Schema } from "effect"
import { optional } from "./schema.js"
import { ephemeral, inventory } from "./event.js"
import { AbsolutePath, NonNegativeInt, PositiveInt, RelativePath } from "./schema.js"

const Changed = ephemeral({
  type: "filesystem.changed",
  schema: {
    file: Schema.String,
    event: Schema.Literals(["add", "change", "unlink"]),
  },
})
export const Event = { Changed, Definitions: inventory(Changed) }
