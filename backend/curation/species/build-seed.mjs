// Builds musicsync-server/src/main/resources/seed/srd-species.json from the
// fixed skeleton (input/species.json), the two passes and the owner's
// rulings (decisions.json, overrides.json).
//
//   - Structure, keys, names, levels, sizes, creature type, species
//     descriptions and SRD trait text come from the skeleton.
//   - Mechanics come from pass 1, and only where pass 2 agrees: the build
//     re-runs compare.mjs's comparison and FAILS on any disagreement that
//     has no override, the same "never guess" rule as the spells build.
//   - Non-SRD descriptions: overrides.json, else pass 1's approved paraphrase.
//   - Every granted spell must exist in srd-spells.json (spec D15: the
//     seeder resolves spells by name, and a miss must never be silent).
//
// Usage: node build-seed.mjs [--dry-run]
import { readFileSync, writeFileSync, readdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { execFileSync } from "node:child_process";
import { applySheetPatches } from "../sheet-values/apply-patches.mjs";

const here = dirname(fileURLToPath(import.meta.url));
const dryRun = process.argv.includes("--dry-run");
const seedDir = join(here, "../../musicsync-server/src/main/resources/seed");
const readJson = (p) => JSON.parse(readFileSync(p, "utf8"));

// 1. Both passes must validate, and compare.mjs must report no unresolved
//    disagreement (every flag it raises must be non-SRD or unsure, both of
//    which the owner has ruled on in decisions.json).
const leaves = readJson(join(here, "input/species.json")).filter((s) => s.role === "leaf");
const loadPass = (dir) => {
  const m = new Map();
  for (const f of readdirSync(join(here, dir)).filter((f) => /^batch-\d+\.json$/.test(f)).sort())
    for (const s of readJson(join(here, dir, f)).species) m.set(s.sourceKey, s);
  return m;
};
const summary = JSON.parse(execFileSync("node", [join(here, "compare.mjs")], { encoding: "utf8" }));
const overrides = readJson(join(here, "overrides.json"));
if (summary.disagree > 0) {
  console.error(`${summary.disagree} disagreement(s) in report.md; add a ruling to overrides.json first`);
  process.exit(1);
}
const A = loadPass("pass1");

// 2. Assemble.
const spellNames = new Set(readJson(join(seedDir, "srd-spells.json")).spells.map((s) => s.name.toLowerCase()));
const problems = [];
const nullIfEmpty = (xs) => (xs && xs.length ? xs : []);
const uses = (u) => (u ? { source: u.source, flat: u.flat ?? null, ability: u.ability ?? null,
  perLevelMultiplier: u.perLevelMultiplier ?? null, rows: nullIfEmpty(u.rows).map((r) => ({ level: r.level, maxUses: r.maxUses ?? null })), regainAt: u.regainAt } : null);
const damage = (d) => ({ die: d.die, amount: d.amount, baseDamage: d.baseDamage ?? null, damageType: d.damageType,
  valueSource: d.valueSource ?? "FLAT", abilityRef: d.abilityRef ?? null, castQuantity: d.castQuantity ?? 1,
  scalingRows: nullIfEmpty(d.scalingRows).map((r) => ({ level: r.level, amount: r.amount ?? null, die: r.die ?? null, flatDamage: r.flatDamage ?? null })) });
const action = (a) => ({ name: a.name, description: a.description, actionType: a.actionType, attack: !!a.attack,
  mainAbility: a.mainAbility ?? null, range: a.range ?? null, durationAmount: a.durationAmount ?? null,
  durationUnit: a.durationUnit ?? null, useCost: a.useCost ?? 1, damages: nullIfEmpty(a.damages).map(damage) });
const passive = (where) => (p) => ({ name: p.name, description: p.description,
  modifications: nullIfEmpty(p.modifications).map((m) => ({ targetType: m.targetType, adjustableValue: m.adjustableValue ?? null,
    skill: m.skill ?? null, savingThrowAbility: m.savingThrowAbility ?? null, speedType: m.speedType ?? null, senseType: m.senseType ?? null,
    type: m.type, valueSource: m.valueSource, flatValue: m.flatValue ?? null, sourceAbility: m.sourceAbility ?? null, label: m.label })),
  conditions: nullIfEmpty(p.conditions).map((c) => ({ condition: c.condition, mode: c.mode })),
  spells: nullIfEmpty(p.spells).map((s) => {
    if (!spellNames.has(s.spellName.toLowerCase())) problems.push(`${where}: spell '${s.spellName}' is not in srd-spells.json`);
    return { spellName: s.spellName, accessType: s.accessType, maxUses: s.maxUses ?? null, regainAt: s.regainAt ?? null };
  }) });
const selection = (s) => (s ? { type: s.type, proficiencyCategory: s.proficiencyCategory ?? null, abilities: nullIfEmpty(s.abilities),
  abilityPurpose: s.abilityPurpose ?? null, allowRepeat: !!s.allowRepeat, spellLevel: s.spellLevel ?? null, spellClass: null,
  pickCounts: s.pickCounts.map((r) => ({ level: r.level, picks: r.picks })) } : null);

const entries = readJson(join(here, "input/species.json")).map((sp) => {
  const base = { sourceKey: sp.sourceKey, name: sp.name, parentSourceKey: sp.parentSourceKey, srd: sp.srd,
    description: sp.description, creatureType: sp.creatureType, sizes: sp.sizes };
  if (sp.role === "parent") return { ...base, spellcastingAbilities: [], features: [] };
  const pass = A.get(sp.sourceKey);
  return {
    ...base,
    spellcastingAbilities: [...pass.spellcastingAbilities].sort(),
    features: sp.features.map((fin) => {
      const f = pass.features.find((x) => x.sourceKey === fin.sourceKey);
      const o = overrides[fin.sourceKey] ?? {};
      const description = o.description ?? (fin.srd ? fin.text : f.description);
      if (!description?.trim()) problems.push(`${fin.sourceKey}: no description`);
      return {
        sourceKey: fin.sourceKey, name: fin.name, level: fin.level, kind: f.kind, description,
        uses: uses(f.uses), selection: selection(f.selection),
        options: nullIfEmpty(f.options).map((op) => ({ sourceKey: op.sourceKey, name: op.name, description: op.description,
          uses: uses(op.uses), actions: nullIfEmpty(op.actions).map(action), passives: nullIfEmpty(op.passives).map(passive(op.sourceKey)) })),
        actions: nullIfEmpty(f.actions).map(action),
        passives: nullIfEmpty(f.passives).map(passive(fin.sourceKey)),
        curationNote: o.curationNote ?? f.curationNote ?? null,
      };
    }),
  };
});

problems.push(...applySheetPatches("srd-species.json", entries));

// 3. File-level checks (the same ones SrdSpeciesSeedFileTest enforces).
const keys = entries.flatMap((e) => [e.sourceKey, ...e.features.flatMap((f) => [f.sourceKey, ...f.options.map((o) => o.sourceKey)])]);
const lower = keys.map((k) => k.toLowerCase());
lower.forEach((k, i) => { if (lower.indexOf(k) !== i) problems.push(`duplicate source key ${k}`); });
if (keys.some((k) => k.length > 64)) problems.push("a source key is longer than 64 characters");
const parents = entries.filter((e) => entries.some((c) => c.parentSourceKey === e.sourceKey));
if (parents.length !== 4 || entries.length - parents.length !== 15) problems.push(`expected 4 parents + 15 leaves`);
for (const p of parents) if (p.features.length) problems.push(`parent ${p.sourceKey} owns features`);
for (const e of entries) if (e.parentSourceKey && entries.find((x) => x.sourceKey === e.parentSourceKey)?.parentSourceKey) problems.push(`${e.sourceKey}: three levels`);
if (problems.length) { console.error(problems.join("\n")); process.exit(1); }

const seedPath = join(seedDir, "srd-species.json");
let version = 1;
try { version = readJson(seedPath).version + 1; } catch { /* first build */ }
const file = { version, generatedAt: new Date().toISOString(), source: "open5e srd-2014 (pinned 4b314ad) + authored non-SRD entries, curated (two passes + owner rulings)", entries };
if (dryRun) console.log(`OK: ${entries.length} species, ${entries.reduce((n, e) => n + e.features.length, 0)} features, version ${version}`);
else { writeFileSync(seedPath, JSON.stringify(file, null, 2) + "\n"); console.log(`wrote ${entries.length} species, version ${version}`); }
