#!/usr/bin/env node
// Snapshot the Open5e SRD 5.1 (srd-2014) backgrounds and their benefits.
//
// Same source as curation/feats/fetch-snapshot.mjs: the Open5e API's own data
// files in its GitHub repository, pinned to the same commit (CC-BY-4.0, see
// musicsync-server/src/main/resources/seed/SRD-ATTRIBUTION.md). Files are
// written unmodified. The SRD 5.1 has exactly one background, Acolyte.
//
// Usage: node curation/backgrounds/fetch-snapshot.mjs
import { writeFileSync, mkdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const COMMIT = "4b314adb19b52ae6caf705f6620311d90ed10a74";
const BASE = `https://raw.githubusercontent.com/open5e/open5e-api/${COMMIT}/data/v2/wizards-of-the-coast/srd-2014`;
const FILES = { Background: 1, BackgroundBenefit: 5 };
const outDir = join(dirname(fileURLToPath(import.meta.url)), "source");
mkdirSync(outDir, { recursive: true });

for (const [name, expected] of Object.entries(FILES)) {
  const res = await fetch(`${BASE}/${name}.json`);
  if (!res.ok) throw new Error(`${name}: HTTP ${res.status}`);
  const text = await res.text();
  const rows = JSON.parse(text);
  if (rows.length !== expected) throw new Error(`${name}: expected ${expected} rows, got ${rows.length}`);
  if (rows.some((r) => r.fields?.document && r.fields.document !== "srd-2014")) throw new Error(`${name}: non-srd-2014 row`);
  writeFileSync(join(outDir, `open5e-srd-2014-${name}.json`), text);
  console.log(`${name}: ${rows.length} rows`);
}
