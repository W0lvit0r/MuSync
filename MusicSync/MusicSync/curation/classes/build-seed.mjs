// Builds musicsync-server/src/main/resources/seed/srd-class-features.json
// from the fixed skeleton (input/classes.json: SRD feature lists, levels and
// text, ASI levels), the owner-approved pass, and overrides.json.
//
// Per class the source pass is decisions.json `use` (default pass 1), or per
// feature `use["<feature key>"]` for SRD classes (features are compared one
// by one); overrides.json replaces whole fields of any feature/option by
// source key. SRD features take their verbatim snapshot text. Ability Score
// Improvement features are generated here, the same for every class: an
// OPTIONS choice between "Ability Score Increase" (ABILITY, SCORE_INCREASE,
// 2 picks, repeat allowed) and "Feat" (FEAT, 1 pick).
//
// The build FAILS on any class the owner hasn't approved, on any spell missing
// from srd-spells.json, on duplicate keys (within this file and against the
// species, feat and subclass seed files: features.source_key is globally
// unique), on keys over 64 characters and on nesting deeper than feats D6.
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
    for (const x of readJson(join(here, dir, f)).classes) m.set(x.classKey, x);
  return m;
};
const passes = { pass1: loadPass("pass1"), pass2: loadPass("pass2") };
const input = readJson(join(here, "input/classes.json"));
const decisions = readJson(join(here, "decisions.json"));
const overrides = readJson(join(here, "overrides.json"));
const spellNames = new Set(readJson(join(seedDir, "srd-spells.json")).spells.map((s) => s.name.toLowerCase()));
const snapshotFeatures = readJson(join(here, "../subclasses/source/open5e-srd-2014-ClassFeature.json"));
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
const selection = (s, pickCounts) => ({ type: s.type, proficiencyCategory: s.proficiencyCategory ?? null, abilities: arr(s.abilities),
  abilityPurpose: s.abilityPurpose ?? null, allowRepeat: !!s.allowRepeat, spellLevel: s.spellLevel ?? null, spellClass: s.spellClass ?? null,
  pickCounts });

// depth 0: a class feature; depth 1: a nested Selection inside an option,
// which carries its parent's level and one pick-count row (feats D6/D8).
function feature(f0, level, description, depth) {
  const f = withOverride(f0.sourceKey, f0);
  if (!description?.trim() && depth === 0) problems.push(`${f.sourceKey}: no description`);
  const s = f.selection;
  const pickCounts = !s ? null : depth === 0 ? arr(s.pickCounts).map((r) => ({ level: r.level, picks: r.picks })) : [{ level, picks: s.picks }];
  return {
    sourceKey: f.sourceKey, name: f.name, level, kind: f.kind, description: description ?? null, uses: uses(f.uses),
    selection: s ? selection(s, pickCounts) : null,
    options: arr(f.options).map((o0) => {
      const o = withOverride(o0.sourceKey, o0);
      if (depth > 0 && arr(o.selections).length) problems.push(`${o.sourceKey}: nested too deep (feats D6)`);
      return { sourceKey: o.sourceKey, name: o.name, description: o.description, uses: uses(o.uses),
        actions: arr(o.actions).map(action), passives: arr(o.passives).map(passive(o.sourceKey)),
        selections: arr(o.selections).map((n) => feature(n, level, n.description ?? null, depth + 1)) };
    }),
    actions: arr(f.actions).map(action), passives: arr(f.passives).map(passive(f.sourceKey)),
    curationNote: f.curationNote ?? null,
  };
}

const ABILITIES = ["STR", "DEX", "CON", "INT", "WIS", "CHA"];
const asiText = (classKey) => snapshotFeatures.find((f) => f.fields.parent === `srd_${classKey}` && f.fields.name === "Ability Score Improvement")?.fields.desc
  ?? snapshotFeatures.find((f) => f.fields.parent === "srd_barbarian" && f.fields.name === "Ability Score Improvement").fields.desc;
const asi = (classKey, level) => {
  const key = `${classKey}.asi-${level}`;
  const nested = (sourceKey, name, sel) => ({ sourceKey, name, level, kind: "CHOICE", description: null, uses: null,
    selection: { type: sel.type, proficiencyCategory: null, abilities: sel.abilities ?? [], abilityPurpose: sel.abilityPurpose ?? null,
      allowRepeat: !!sel.allowRepeat, spellLevel: null, spellClass: null, pickCounts: [{ level, picks: sel.picks }] },
    options: [], actions: [], passives: [], curationNote: null });
  const option = (sourceKey, name, description, selections) => ({ sourceKey, name, description, uses: null, actions: [], passives: [], selections });
  return {
    sourceKey: key, name: "Ability Score Improvement", level, kind: "CHOICE", description: asiText(classKey), uses: null,
    selection: { type: "OPTIONS", proficiencyCategory: null, abilities: [], abilityPurpose: null, allowRepeat: false, spellLevel: null,
      spellClass: null, pickCounts: [{ level, picks: 1 }] },
    options: [
      option(`${key}.scores`, "Ability Score Increase", "Increase one ability score by 2, or two ability scores by 1 each (no score above 20).",
        [nested(`${key}.scores.abilities`, "Abilities", { type: "ABILITY", abilities: ABILITIES, abilityPurpose: "SCORE_INCREASE", allowRepeat: true, picks: 2 })]),
      option(`${key}.feat`, "Feat", "Take a feat instead of increasing your ability scores (optional rule).",
        [nested(`${key}.feat.feat`, "Feat", { type: "FEAT", picks: 1 })]),
    ],
    actions: [], passives: [], curationNote: "Picks are applied (character creation B2a); the Feat option's own pick arrives with part B2b.",
  };
};

const approved = new Set(decisions.approved ?? []);
const use = decisions.use ?? {};
const entries = input.map((cin) => {
  if (!approved.has(cin.classKey)) problems.push(`${cin.classKey}: not approved by the owner (decisions.json "approved")`);
  const classPass = use[cin.classKey] ?? "pass1";
  const src = passes[classPass].get(cin.classKey);
  if (!src) { problems.push(`${cin.classKey}: missing from ${classPass}`); return null; }
  let features;
  if (cin.srd) {
    features = cin.features.map((fin) => {
      const pass = use[fin.sourceKey] ?? classPass;
      const f = passes[pass].get(cin.classKey)?.features.find((x) => x.sourceKey === fin.sourceKey);
      if (!f) { problems.push(`${fin.sourceKey}: missing from ${pass}`); return null; }
      return feature(f, fin.level, overrides[fin.sourceKey]?.description ?? fin.text, 0);
    }).filter(Boolean);
  } else {
    features = arr(src.features).map((f) => feature(f, (overrides[f.sourceKey]?.level ?? f.level), overrides[f.sourceKey]?.description ?? f.description, 0));
  }
  features.push(...cin.asiLevels.map((level) => asi(cin.classKey, level)));
  features.sort((a, b) => a.level - b.level);
  return { classKey: cin.classKey, srd: cin.srd, features };
}).filter(Boolean);

problems.push(...applySheetPatches("srd-class-features.json", entries));

const collectKeys = (node, into) => {
  if (Array.isArray(node)) node.forEach((x) => collectKeys(x, into));
  else if (node && typeof node === "object") for (const [k, v] of Object.entries(node)) { if (k === "sourceKey") into.push(v); else collectKeys(v, into); }
  return into;
};
const keys = collectKeys(entries, []);
const lower = keys.map((k) => k.toLowerCase());
lower.forEach((k, i) => { if (lower.indexOf(k) !== i) problems.push(`duplicate source key ${k}`); });
keys.filter((k) => k.length > 64).forEach((k) => problems.push(`source key longer than 64 characters: ${k}`));
const others = new Set(["srd-species.json", "srd-feats.json", "srd-subclasses.json"]
  .flatMap((f) => collectKeys(readJson(join(seedDir, f)), [])).map((k) => k.toLowerCase()));
lower.filter((k) => others.has(k)).forEach((k) => problems.push(`source key ${k} is already used by another seed file`));
if (entries.length !== 13) problems.push(`expected 13 classes, got ${entries.length}`);
if (problems.length) { console.error([...new Set(problems)].join("\n")); process.exit(1); }

const seedPath = join(seedDir, "srd-class-features.json");
let version = 1;
try { version = readJson(seedPath).version + 1; } catch { /* first build */ }
const file = { version, generatedAt: new Date().toISOString(),
  source: "open5e srd-2014 (12 SRD classes, pinned 4b314ad) + authored TCE Artificer, curated (two passes + owner review)", entries };
const count = entries.reduce((n, e) => n + e.features.length, 0);
if (dryRun) console.log(`OK: ${entries.length} classes, ${count} features, version ${version}`);
else { writeFileSync(seedPath, JSON.stringify(file, null, 2) + "\n"); console.log(`wrote ${entries.length} classes, ${count} features, version ${version}`); }
