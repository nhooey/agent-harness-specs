export { CallID, Error } from "@opencode/schema/tool"
export type { Metadata, Options, Result } from "@opencode/schema/tool"

import { Tool } from "@opencode/schema/tool"
import type { Agent } from "@opencode/schema/agent"
import type { Session } from "@opencode/schema/session"
import type { SessionMessage } from "@opencode/schema/session-message"
import type { Types } from "effect"
import type { Hooks, Transform } from "./registration.js"

export interface ToolContext extends Omit<Tool.Context, "progress" | "cancel"> {
  /**
   * Aborted when the call is interrupted, and when the user stops the call if the tool has read this property.
   * Reading it (spreading the context reads it too) opts the tool into a cooperative stop: on the user's stop the
   * signal aborts and whatever the tool then returns or throws is still reported as the call's result. A tool
