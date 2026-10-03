// Builds musicsync-server/src/main/resources/seed/srd-feats.json from the
// fixed 42-feat skeleton (input/feats.json), the approved pass, and the
// owner's rulings (decisions.json, overrides.json).
//
// Every feat is authored (41 non-SRD) or owner-reviewed (Grappler), so the
// source of truth per feat is decisions.json's `use` choice ("pass1" or
// "pass2"), defaulting to pass 1. overrides.json then replaces whole fields of
// a feat or of any part/option by source key. Names come from the skeleton.
// The build FAILS on any feat the owner hasn't approved (decisions.json
// "approved"), on any spell missing from srd-spells.json, and on the same
// structural rules SrdFeatSeedFileTest checks.
//
// Usage: node build-seed.mjs [--dry-run]
import { readFileSync, writeFileSync, readdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { applySheetPatches } from "../sheet-values/apply-patches.mjs";

const here = dirname(fileURLToPath(import.meta.url));
const dryRun = process.argv.includes("--dry-run");
const seedDir = join(here, "../../musicsync-server/src/main/resources/seed");
const readJson = (p) => JSON.parse(readFileSync(p, "utf8"));
const loadPass = (dir) => {
  const m = new Map();
  for (const f of readdirSync(join(here, dir)).filter((f) => /^batch-\d+\.json$/.test(f)).sort())
    for (const x of readJson(join(here, dir, f)).feats) m.set(x.sourceKey, x);
  return m;
};
const passes = { pass1: loadPass("pass1"), pass2: loadPass("pass2") };
const input = readJson(join(here, "input/feats.json"));
const decisions = readJson(join(here, "decisions.json"));
const overrides = readJson(join(here, "overrides.json"));
const spellNames = new Set(readJson(join(seedDir, "srd-spells.json")).spells.map((s) => s.name.toLowerCase()));
const problems = [];

const arr = (xs) => (Array.isArray(xs) ? xs : []);
const uses = (u) => (u ? { source: u.source, flat: u.flat ?? null, ability: u.ability ?? null, perLevelMultiplier: u.perLevelMultiplier ?? null,
  rows: arr(u.rows).map((r) => ({ level: r.level, maxUses: r.maxUses ?? null })), regainAt: u.regainAt } : null);
const damage = (d) => ({ die: d.die, amount: d.amount, baseDamage: d.baseDamage ?? null, damageType: d.damageType, valueSource: d.valueSource ?? "FLAT",
  abilityRef: d.abilityRef ?? null, castQuantity: d.castQuantity ?? 1,
  scalingRows: arr(d.scalingRows).map((r) => ({ level: r.level, amount: r.amount ?? null, die: r.die ?? null, flatDamage: r.flatDamage ?? null })) });
const action = (a) => ({ name: a.name, description: a.description, actionType: a.actionType, attack: !!a.attack, mainAbility: a.mainAbility ?? null,
  range: a.range ?? null, durationAmount: a.durationAmount ?? null, durationUnit: a.durationUnit ?? null, useCost: a.useCost ?? 1, damages: arr(a.damages).map(damage) });
const passive = (w) => (p) => ({ name: p.name, description: p.description,
  modifications: arr(p.modifications).map((m) => ({ targetType: m.targetType, adjustableValue: m.adjustableValue ?? null, skill: m.skill ?? null,
    savingThrowAbility: m.savingThrowAbility ?? null, speedType: m.speedType ?? null, senseType: m.senseType ?? null, type: m.type,
    valueSource: m.valueSource, flatValue: m.flatValue ?? null, sourceAbility: m.sourceAbility ?? null, label: m.label })),
  conditions: arr(p.conditions).map((c) => ({ condition: c.condition, mode: c.mode })),
  spells: arr(p.spells).map((s) => {
    if (!spellNames.has(String(s.spellName).toLowerCase())) problems.push(`${w}: spell '${s.spellName}' is not in srd-spells.json`);
    return { spellName: s.spellName, accessType: s.accessType, maxUses: s.maxUses ?? null, regainAt: s.regainAt ?? null };
  }) });
const withOverride = (key, obj) => ({ ...obj, ...(overrides[key] ?? {}) });
function part(p) {
  const x = withOverride(p.sourceKey, p);
  const s = x.selection;
  return {
    sourceKey: x.sourceKey, name: x.name, kind: x.kind, description: x.description, uses: uses(x.uses),
    selection: s ? { type: s.type, proficiencyCategory: s.proficiencyCategory ?? null, abilities: arr(s.abilities), abilityPurpose: s.abilityPurpose ?? null,
      allowRepeat: !!s.allowRepeat, spellLevel: s.spellLevel ?? null, spellClass: s.spellClass ?? null, picks: s.picks,
      secondProficiencyCategory: s.secondProficiencyCategory ?? null, grantsSavingThrow: !!s.grantsSavingThrow,
      ritualOnly: !!s.ritualOnly, attackRollOnly: !!s.attackRollOnly, spellAccess: s.spellAccess ?? null,
      spellUses: s.spellUses ?? null, spellRegainAt: s.spellRegainAt ?? null } : null,
    options: arr(x.options).map((o0) => {
      const o = withOverride(o0.sourceKey, o0);
      return { sourceKey: o.sourceKey, name: o.name, description: o.description, uses: uses(o.uses), actions: arr(o.actions).map(action),
        passives: arr(o.passives).map(passive(o.sourceKey)), selections: arr(o.selections).map(part) };
    }),
    actions: arr(x.actions).map(action), passives: arr(x.passives).map(passive(x.sourceKey)), curationNote: x.curationNote ?? null,
  };
}

const approved = new Set(decisions.approved ?? []);
const use = decisions.use ?? {};
const entries = input.map((fin) => {
  if (!approved.has(fin.sourceKey)) problems.push(`${fin.sourceKey}: not approved by the owner (decisions.json "approved")`);
  const src = passes[use[fin.sourceKey] ?? "pass1"].get(fin.sourceKey);
  if (!src) { problems.push(`${fin.sourceKey}: missing from ${use[fin.sourceKey] ?? "pass1"}`); return null; }
  const f = withOverride(fin.sourceKey, src);
  return {
    sourceKey: fin.sourceKey, name: fin.name, srd: fin.srd, repeatable: !!f.repeatable, description: f.description,
    prerequisites: arr(f.prerequisites).map((p) => ({ type: p.type, value: p.value ?? null, abilities: arr(p.abilities), proficiencyCategory: p.proficiencyCategory ?? null,
      proficiencyValue: p.proficiencyValue ?? null, requiredFeat: p.requiredFeat ?? null, text: p.text ?? null })),
    parts: arr(f.parts).map(part), curationNote: f.curationNote ?? null,
  };
}).filter(Boolean);

problems.push(...applySheetPatches("srd-feats.json", entries));

const keys = [];
const walk = (parts) => parts.forEach((p) => { keys.push(p.sourceKey); p.options.forEach((o) => { keys.push(o.sourceKey); walk(o.selections); }); });
entries.forEach((e) => { keys.push(e.sourceKey); walk(e.parts); });
const lower = keys.map((k) => k.toLowerCase());
lower.forEach((k, i) => { if (lower.indexOf(k) !== i) problems.push(`duplicate source key ${k}`); });
if (entries.length !== 42) problems.push(`expected 42 feats, got ${entries.length}`);
if (problems.length) { console.error([...new Set(problems)].join("\n")); process.exit(1); }

const seedPath = join(seedDir, "srd-feats.json");
let version = 1;
try { version = readJson(seedPath).version + 1; } catch { /* first build */ }
const file = { version, generatedAt: new Date().toISOString(), source: "open5e srd-2014 (Grappler, pinned 4b314ad) + 41 authored PHB 2014 feats, curated (two passes + owner review)", entries };
if (dryRun) console.log(`OK: ${entries.length} feats, ${keys.length - entries.length} parts/options, version ${version}`);
else { writeFileSync(seedPath, JSON.stringify(file, null, 2) + "\n"); console.log(`wrote ${entries.length} feats, version ${version}`); }
