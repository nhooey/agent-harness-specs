export * as Instructions from "./index.js"

import { createHash } from "crypto"
import { Instruction } from "@opencode/schema/instruction"
import { Data, Effect, Option, Schema } from "effect"
import { canonicalJson } from "../util/canonical-json.js"

export const Key = Instruction.Key
export type Key = Instruction.Key
export const Hash = Instruction.Hash
export type Hash = Instruction.Hash
export const Values = Instruction.Values
export type Values = Instruction.Values
export const Delta = Instruction.Delta
export type Delta = Instruction.Delta
