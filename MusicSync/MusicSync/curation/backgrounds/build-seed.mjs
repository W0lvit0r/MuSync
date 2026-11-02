// Builds musicsync-server/src/main/resources/seed/srd-backgrounds.json from
// the Open5e SRD snapshot (source/), the structure in input/backgrounds.json
// and the owner's approvals (decisions.json).
//
// Text comes from the snapshot, never from memory: a background's description
// is the SRD's `desc` (plus the input's `corrections`), its parts' texts are the benefits' `desc`. The input
// holds only structure (gold, skills, language picks, equipment rows), and the
// build checks it against the snapshot (skills, language count and gold must
// agree with the benefit texts).
//
// The build FAILS on an entry the owner hasn't approved (decisions.json
// "approved"; only acolyte), on an equipment name that is neither in
// `gearItems` nor in V9__seed_adventuring_gear.sql, on a gear item V9 already
// has, and on the structural rules SrdBackgroundSeedFileTest checks.
//
// Usage: node build-seed.mjs [--dry-run]
import { readFileSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const dryRun = process.argv.includes("--dry-run");
const resources = join(here, "../../musicsync-server/src/main/resources");
const readJson = (p) => JSON.parse(readFileSync(p, "utf8"));
const problems = [];

const backgrounds = readJson(join(here, "source/open5e-srd-2014-Background.json"));
const benefits = readJson(join(here, "source/open5e-srd-2014-BackgroundBenefit.json"));
const input = readJson(join(here, "input/backgrounds.json"));
const decisions = readJson(join(here, "decisions.json"));
const v9 = readFileSync(join(resources, "db/migration/V9__seed_adventuring_gear.sql"), "utf8");
const approved = new Set(decisions.approved ?? []);

// The snapshot uses CRLF; the seed stores LF.
const text = (s) => s.replace(/\r\n/g, "\n").trim();
const slug = (name) => name.toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "");
const NUMBERS = { one: 1, two: 2, three: 3, four: 4 };

const gearItems = input.gearItems.map((g) => ({ name: g.name, weight: g.weight ?? null, value: g.value ?? null }));
const gearNames = new Set();
for (const g of gearItems) {
  if (gearNames.has(g.name)) problems.push(`gear item '${g.name}' listed twice`);
  gearNames.add(g.name);
  if (v9.includes(`'${g.name}'`)) problems.push(`gear item '${g.name}' is already in V9`);
}

const entries = input.entries.map((fin) => {
  if (!approved.has(fin.sourceKey)) problems.push(`${fin.sourceKey}: not approved by the owner (decisions.json "approved")`);
  const bg = backgrounds.find((b) => b.pk === fin.snapshotKey);
  if (!bg) { problems.push(`${fin.sourceKey}: ${fin.snapshotKey} is not in the snapshot`); return null; }
  const benefit = (type) => {
    const b = benefits.find((x) => x.fields.parent === fin.snapshotKey && x.fields.type === type);
    if (!b) problems.push(`${fin.sourceKey}: snapshot has no '${type}' benefit`);
    return b;
  };
  const skills = benefit("skill_proficiency");
  const languages = benefit("language");
  const feature = benefit("feature");
  const equipment = benefit("equipment");
  if (!skills || !languages || !feature || !equipment) return null;

  const snapshotSkills = skills.fields.desc.split(",").map((s) => s.trim());
  if (JSON.stringify(snapshotSkills) !== JSON.stringify(fin.skills))
    problems.push(`${fin.sourceKey}: skills ${JSON.stringify(fin.skills)} differ from the snapshot's '${skills.fields.desc}'`);
  const picks = NUMBERS[languages.fields.desc.trim().split(/\s+/)[0].toLowerCase()];
  if (picks !== fin.languagePicks) problems.push(`${fin.sourceKey}: language picks ${fin.languagePicks} differ from the snapshot's '${languages.fields.desc}'`);
  const gp = /(\d+) gp\b/.exec(equipment.fields.desc);
  if (!gp || Number(gp[1]) !== fin.gold) problems.push(`${fin.sourceKey}: gold ${fin.gold} differs from the snapshot's '${equipment.fields.desc}'`);

  for (const q of fin.equipment) {
    if (!Number.isInteger(q.quantity) || q.quantity < 1) problems.push(`${fin.sourceKey}: equipment quantity ${q.quantity}`);
    if (!q.items.length) problems.push(`${fin.sourceKey}: an equipment row has no items`);
    if (q.items.length > 1 && !q.label) problems.push(`${fin.sourceKey}: a choice row needs a label`);
    for (const item of q.items) {
      if (!gearNames.has(item) && !v9.includes(`'${item}'`)) problems.push(`${fin.sourceKey}: equipment '${item}' is neither in gearItems nor in V9`);
    }
  }

  // Input `corrections` ([{from, to}]) fix text the snapshot damaged; a `from`
  // that is not found fails the build.
  let description = text(bg.fields.desc);
  for (const c of fin.corrections ?? []) {
    if (!description.includes(c.from)) problems.push(`${fin.sourceKey}: correction not found in the description: '${c.from}'`);
    else description = description.replace(c.from, () => c.to);
  }

  return {
    sourceKey: fin.sourceKey, name: fin.name, srd: fin.srd, description, gold: fin.gold,
    equipment: fin.equipment.map((q) => ({ quantity: q.quantity, label: q.label ?? null, items: q.items })),
    parts: [
      {
        sourceKey: `${fin.sourceKey}.${slug(skills.fields.name)}`, name: skills.fields.name, kind: "GRANTED",
        description: text(skills.fields.desc), selection: null,
        passives: [{
          name: skills.fields.name, description: `You have proficiency in the ${fin.skills.join(" and ")} skills.`,
          modifications: [], conditions: [], spells: [],
          proficiencies: fin.skills.map((skill) => ({ category: "SKILL", value: null, skill, level: "FULL", firstClassOnly: false })),
        }],
        curationNote: null,
      },
      {
        sourceKey: `${fin.sourceKey}.${slug(languages.fields.name)}`, name: languages.fields.name, kind: "CHOICE",
        description: text(languages.fields.desc),
        selection: { type: "PROFICIENCY", proficiencyCategory: "LANGUAGE", picks: fin.languagePicks },
        passives: [], curationNote: "Any languages: no allowed values.",
      },
      {
        sourceKey: `${fin.sourceKey}.${slug(feature.fields.name)}`, name: feature.fields.name, kind: "GRANTED",
        description: text(feature.fields.desc), selection: null, passives: [], curationNote: null,
      },
    ],
    curationNote: fin.curationNote ?? null,
  };
}).filter(Boolean);

const keys = [];
entries.forEach((e) => { keys.push(e.sourceKey); e.parts.forEach((p) => keys.push(p.sourceKey)); });
keys.forEach((k, i) => {
  if (keys.indexOf(k) !== i) problems.push(`duplicate source key ${k}`);
  if (k.length > 64) problems.push(`source key ${k} is longer than 64`);
});
entries.forEach((e) => {
  if (e.name.length > 120) problems.push(`${e.sourceKey}: name too long`);
  e.parts.forEach((p) => { if (!p.description) problems.push(`${p.sourceKey}: blank description`); });
});
if (problems.length) { console.error([...new Set(problems)].join("\n")); process.exit(1); }

const seedPath = join(resources, "seed/srd-backgrounds.json");
let version = 1;
try { version = readJson(seedPath).version + 1; } catch { /* first build */ }
const file = { version, generatedAt: new Date().toISOString(), source: "open5e srd-2014 (Acolyte, pinned 4b314ad), CC-BY-4.0, see seed/SRD-ATTRIBUTION.md", gearItems, entries };
if (dryRun) console.log(`OK: ${entries.length} backgrounds, ${gearItems.length} gear items, version ${version}`);
else { writeFileSync(seedPath, JSON.stringify(file, null, 2) + "\n"); console.log(`wrote ${entries.length} backgrounds, version ${version}`); }
