// Builds musicsync-server/src/main/resources/seed/srd-backgrounds.json from
// the Open5e SRD snapshot (source/), the structure in input/backgrounds.json
// and the owner's approvals (decisions.json).
//
// Two kinds of entry:
//   - "srd": true (Acolyte). Text comes from the snapshot, never from memory:
//     the description is the SRD's `desc` (plus the input's `corrections`), the
//     parts' texts are the benefits' `desc`. The input holds only structure
//     (gold, skills, language picks, equipment rows), and the build checks it
//     against the snapshot (skills, language count and gold must agree).
//   - "srd": false (the 12 other PHB 2014 backgrounds). Authored: the input
//     carries the entry's own `description`, its fixed `tools` (ToolProficiency
//     constants), its `toolChoices` ({name, description, picks, allowed}), its
//     `languagePicks` (0 = no language part) and its `feature` ({name,
//     description}). Only mechanics come from the book; every text is our own.
//
// The build FAILS on an entry the owner hasn't approved (decisions.json
// "approved"), on an equipment name that is neither in `gearItems` nor in
// V9__seed_adventuring_gear.sql / V8__seed_mundane_weapons_and_armor.sql, on a
// gear item V9/V8 already has, on a tool that is not a ToolProficiency
// constant, and on the structural rules SrdBackgroundSeedFileTest checks.
//
// Usage: node build-seed.mjs [--dry-run | --preview]
//   --dry-run  checks everything, writes nothing.
//   --preview  skips ONLY the approval check and writes nothing but
//              preview/srd-backgrounds.preview.json (never the seed), so
//              unapproved content can be validated and reviewed.
import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const dryRun = process.argv.includes("--dry-run");
const preview = process.argv.includes("--preview");
const resources = join(here, "../../musicsync-server/src/main/resources");
const readJson = (p) => JSON.parse(readFileSync(p, "utf8"));
const problems = [];

const backgrounds = readJson(join(here, "source/open5e-srd-2014-Background.json"));
const benefits = readJson(join(here, "source/open5e-srd-2014-BackgroundBenefit.json"));
const input = readJson(join(here, "input/backgrounds.json"));
const decisions = readJson(join(here, "decisions.json"));
const v9 = readFileSync(join(resources, "db/migration/V9__seed_adventuring_gear.sql"), "utf8");
const v8 = readFileSync(join(resources, "db/migration/V8__seed_mundane_weapons_and_armor.sql"), "utf8");
const toolEnum = readFileSync(join(here, "../../musicsync-common/src/main/java/org/wolvitor/enums/ToolProficiency.java"), "utf8");
const approved = new Set(decisions.approved ?? []);

// ToolProficiency constant -> display name ("DISGUISE_KIT" -> "Disguise Kit").
const TOOLS = new Map([...toolEnum.matchAll(/^\s*([A-Z_]+)\("([^"]+)"\)/gm)].map((m) => [m[1], m[2]]));
// How a tool reads in the "You have proficiency with ..." sentence when "the <name>" doesn't.
const TOOL_PHRASE = { VEHICLES_LAND: "land vehicles", VEHICLES_WATER: "water vehicles" };
const PHB_SKILLS = new Set(["Acrobatics", "Animal Handling", "Arcana", "Athletics", "Deception", "History", "Insight",
  "Intimidation", "Investigation", "Medicine", "Nature", "Perception", "Performance", "Persuasion", "Religion",
  "Sleight of Hand", "Stealth", "Survival"]);

// The snapshot uses CRLF; the seed stores LF.
const text = (s) => s.replace(/\r\n/g, "\n").trim();
const slug = (name) => name.toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "");
const NUMBERS = { one: 1, two: 2, three: 3, four: 4 };
// A catalogue name as the migrations' SQL literals spell it ("Thieves'' Tools").
const sqlLiteral = (name) => `'${name.replace(/'/g, "''")}'`;
const inCatalogue = (name) => v9.includes(sqlLiteral(name)) || v8.includes(sqlLiteral(name));
const andList = (xs) => (xs.length <= 2 ? xs.join(" and ") : `${xs.slice(0, -1).join(", ")} and ${xs.at(-1)}`);

const gearItems = input.gearItems.map((g) => ({ name: g.name, weight: g.weight ?? null, value: g.value ?? null }));
const gearNames = new Set();
for (const g of gearItems) {
  if (gearNames.has(g.name)) problems.push(`gear item '${g.name}' listed twice`);
  gearNames.add(g.name);
  if (inCatalogue(g.name)) problems.push(`gear item '${g.name}' is already in V9/V8`);
}

const skillPart = (key, skills) => ({
  sourceKey: `${key}.skill-proficiencies`, name: "Skill Proficiencies", kind: "GRANTED",
  description: skills.join(", "), selection: null,
  passives: [{
    name: "Skill Proficiencies", description: `You have proficiency in the ${skills.join(" and ")} skills.`,
    modifications: [], conditions: [], spells: [],
    proficiencies: skills.map((skill) => ({ category: "SKILL", value: null, skill, level: "FULL", firstClassOnly: false })),
  }],
  curationNote: null,
});

const languagePart = (key, name, description, picks) => ({
  sourceKey: `${key}.${slug(name)}`, name, kind: "CHOICE", description,
  selection: { type: "PROFICIENCY", proficiencyCategory: "LANGUAGE", picks, allowedValues: [] },
  passives: [], curationNote: "Any languages: no allowed values.",
});

function checkEquipment(fin) {
  for (const q of fin.equipment) {
    if (!Number.isInteger(q.quantity) || q.quantity < 1) problems.push(`${fin.sourceKey}: equipment quantity ${q.quantity}`);
    if (!q.items.length) problems.push(`${fin.sourceKey}: an equipment row has no items`);
    if (q.items.length > 1 && !q.label) problems.push(`${fin.sourceKey}: a choice row needs a label`);
    if (new Set(q.items).size !== q.items.length) problems.push(`${fin.sourceKey}: an equipment row lists an item twice`);
    for (const item of q.items) {
      if (!gearNames.has(item) && !inCatalogue(item)) problems.push(`${fin.sourceKey}: equipment '${item}' is neither in gearItems nor in V9/V8`);
    }
  }
  return fin.equipment.map((q) => ({ quantity: q.quantity, label: q.label ?? null, items: q.items }));
}

function srdEntry(fin) {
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

  // Input `corrections` ([{from, to}]) fix text the snapshot damaged; a `from`
  // that is not found fails the build.
  let description = text(bg.fields.desc);
  for (const c of fin.corrections ?? []) {
    if (!description.includes(c.from)) problems.push(`${fin.sourceKey}: correction not found in the description: '${c.from}'`);
    else description = description.replace(c.from, () => c.to);
  }

  const skillsPart = skillPart(fin.sourceKey, fin.skills);
  skillsPart.sourceKey = `${fin.sourceKey}.${slug(skills.fields.name)}`;
  skillsPart.name = skills.fields.name;
  skillsPart.description = text(skills.fields.desc);
  skillsPart.passives[0].name = skills.fields.name;
  return {
    sourceKey: fin.sourceKey, name: fin.name, srd: fin.srd, description, gold: fin.gold,
    equipment: checkEquipment(fin),
    parts: [
      skillsPart,
      languagePart(fin.sourceKey, languages.fields.name, text(languages.fields.desc), fin.languagePicks),
      {
        sourceKey: `${fin.sourceKey}.${slug(feature.fields.name)}`, name: feature.fields.name, kind: "GRANTED",
        description: text(feature.fields.desc), selection: null, passives: [], curationNote: null,
      },
    ],
    curationNote: fin.curationNote ?? null,
  };
}

const LANGUAGE_TEXT = { 1: "One of your choice", 2: "Two of your choice" };

function authoredEntry(fin) {
  const key = fin.sourceKey;
  if (fin.snapshotKey || fin.corrections) problems.push(`${key}: an authored entry has no snapshot text`);
  if (!fin.description?.trim()) problems.push(`${key}: an authored entry needs a description`);
  if (!fin.feature?.name?.trim() || !fin.feature?.description?.trim()) problems.push(`${key}: an authored entry needs a feature name and text`);
  if (!Number.isInteger(fin.gold) || fin.gold < 0) problems.push(`${key}: gold ${fin.gold}`);
  for (const s of fin.skills) if (!PHB_SKILLS.has(s)) problems.push(`${key}: '${s}' is not a PHB skill`);
  const tools = fin.tools ?? [];
  for (const t of tools) if (!TOOLS.has(t)) problems.push(`${key}: tool '${t}' is not a ToolProficiency constant`);
  const languagePicks = fin.languagePicks ?? 0;
  if (!Number.isInteger(languagePicks) || languagePicks < 0 || languagePicks > 2) problems.push(`${key}: language picks ${languagePicks}`);

  const parts = [skillPart(key, fin.skills)];
  if (tools.length) {
    const names = tools.map((t) => TOOLS.get(t) ?? t);
    parts.push({
      sourceKey: `${key}.tool-proficiencies`, name: "Tool Proficiencies", kind: "GRANTED",
      description: names.join(", "), selection: null,
      passives: [{
        name: "Tool Proficiencies", description: `You have proficiency with ${andList(tools.map((t, i) => TOOL_PHRASE[t] ?? `the ${names[i].toLowerCase()}`))}.`,
        modifications: [], conditions: [], spells: [],
        proficiencies: tools.map((value) => ({ category: "TOOL", value, skill: null, level: null, firstClassOnly: false })),
      }],
      curationNote: fin.toolsNote ?? null,
    });
  }
  for (const c of fin.toolChoices ?? []) {
    const allowed = c.allowed ?? [];
    for (const t of allowed) if (!TOOLS.has(t)) problems.push(`${key}: allowed tool '${t}' is not a ToolProficiency constant`);
    if (new Set(allowed).size !== allowed.length) problems.push(`${key}: '${c.name}' lists a tool twice`);
    if (!Number.isInteger(c.picks) || c.picks < 1 || (allowed.length && c.picks > allowed.length)) problems.push(`${key}: '${c.name}' picks ${c.picks}`);
    for (const t of allowed) if (tools.includes(t)) problems.push(`${key}: '${c.name}' offers '${t}', which is already granted`);
    parts.push({
      sourceKey: `${key}.${slug(c.name)}`, name: c.name, kind: "CHOICE", description: c.description,
      selection: { type: "PROFICIENCY", proficiencyCategory: "TOOL", picks: c.picks, allowedValues: allowed },
      passives: [], curationNote: c.curationNote ?? null,
    });
  }
  if (languagePicks > 0) parts.push(languagePart(key, "Languages", LANGUAGE_TEXT[languagePicks], languagePicks));
  parts.push({
    sourceKey: `${key}.${slug(fin.feature.name)}`, name: fin.feature.name, kind: "GRANTED",
    description: fin.feature.description.trim(), selection: null, passives: [],
    curationNote: "Authored summary of the PHB feature (our own words); text only, nothing modeled.",
  });
  return {
    sourceKey: key, name: fin.name, srd: false, description: fin.description.trim(), gold: fin.gold,
    equipment: checkEquipment(fin), parts, curationNote: fin.curationNote ?? null,
  };
}

const entries = input.entries.map((fin) => {
  if (!preview && !approved.has(fin.sourceKey)) problems.push(`${fin.sourceKey}: not approved by the owner (decisions.json "approved")`);
  return fin.srd ? srdEntry(fin) : authoredEntry(fin);
}).filter(Boolean);

const keys = [];
entries.forEach((e) => { keys.push(e.sourceKey); e.parts.forEach((p) => keys.push(p.sourceKey)); });
keys.forEach((k, i) => {
  if (keys.indexOf(k) !== i) problems.push(`duplicate source key ${k}`);
  if (k.length > 64) problems.push(`source key ${k} is longer than 64`);
});
const names = entries.map((e) => e.name.trim().toLowerCase());
names.forEach((n, i) => { if (names.indexOf(n) !== i) problems.push(`duplicate background name ${n}`); });
entries.forEach((e) => {
  if (e.name.length > 120) problems.push(`${e.sourceKey}: name too long`);
  e.parts.forEach((p) => {
    if (!p.description) problems.push(`${p.sourceKey}: blank description`);
    if (p.name.length > 120) problems.push(`${p.sourceKey}: name too long`);
  });
});
const used = new Set(entries.flatMap((e) => e.equipment.flatMap((q) => q.items)));
for (const g of gearItems) if (!used.has(g.name)) problems.push(`gear item '${g.name}' is not used by any background`);
if (problems.length) { console.error([...new Set(problems)].join("\n")); process.exit(1); }

const seedPath = join(resources, "seed/srd-backgrounds.json");
let version = 1;
try { version = readJson(seedPath).version + 1; } catch { /* first build */ }
const authored = entries.filter((e) => !e.srd).length;
const source = "open5e srd-2014 (Acolyte, pinned 4b314ad), CC-BY-4.0, see seed/SRD-ATTRIBUTION.md"
  + (authored ? ` + ${authored} authored PHB 2014 backgrounds (mechanics from the book, all text our own)` : "");
const file = { version, generatedAt: new Date().toISOString(), source, gearItems, entries };
const summary = `${entries.length} backgrounds (${authored} authored), ${gearItems.length} gear items, version ${version}`;
if (preview) {
  const unapproved = entries.filter((e) => !approved.has(e.sourceKey)).map((e) => e.sourceKey);
  const out = join(here, "preview/srd-backgrounds.preview.json");
  mkdirSync(dirname(out), { recursive: true });
  writeFileSync(out, JSON.stringify(file, null, 2) + "\n");
  console.log(`PREVIEW (not the seed): ${summary}; awaiting approval: ${unapproved.join(", ") || "none"}`);
} else if (dryRun) console.log(`OK: ${summary}`);
else { writeFileSync(seedPath, JSON.stringify(file, null, 2) + "\n"); console.log(`wrote ${summary}`); }
