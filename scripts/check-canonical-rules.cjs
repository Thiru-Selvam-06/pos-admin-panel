"use strict";
const fs = require("node:fs");
const path = require("node:path");
const {createHash} = require("node:crypto");
const root = path.resolve(__dirname, "..");
const pin = JSON.parse(fs.readFileSync(path.join(root, "firestore.canonical.json")));
const actual = createHash("sha256").update(fs.readFileSync(path.join(root, "firestore.rules"), "utf8").replace(/\r\n/g, "\n")).digest("hex");
if (pin.sourceRepository !== "Thiru-Selvam-06/MarkOS" || pin.database !== "(default)" || actual !== pin.sha256) {
  throw new Error("CANONICAL_RULES_DRIFT: update through MarkOS/scripts/sync-canonical-rules.cjs after review");
}
console.log("Canonical default-database Rules hash verified; pos-control Rules remain separate.");
