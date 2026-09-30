// Applies curation/sheet-values/patches.json (derived-sheet-values plan,
// Task 4 / amendments A7-A9) to a seed file's entries, in place, just
// before a build-seed.mjs writes it. Every build calls it, so a rebuild
// never loses the grants. Also guarantees the keys the Java seeders now
// require: `proficiencies` on every passive, `spellcastingAbility` on every
// subclass entry. A patch that targets a key the file doesn't have FAILS
// the build -- never guess (same rule as every other curation step).
import { readFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const patches = JSON.parse(readFileSync(join(here, "patches.json"), "utf8"));

const passiveShape = (p) => ({
  name: p.name, description: p.description,
  modifications: (p.modifications ?? []).map((m) => ({ targetType: m.targetType, adjustableValue: m.adjustableValue ?? null,
    skill: m.skill ?? null, savingThrowAbility: m.savingThrowAbility ?? null, speedType: m.speedType ?? null,
    senseType: m.senseType ?? null, type: m.type, valueSource: m.valueSource, flatValue: m.flatValue ?? null,
    sourceAbility: m.sourceAbility ?? null, label: m.label })),
  conditions: p.conditions ?? [],
  spells: p.spells ?? [],
  proficiencies: (p.proficiencies ?? []).map((g) => ({ category: g.category, value: g.value ?? null,
    skill: g.skill ?? null, level: g.level ?? null, firstClassOnly: !!g.firstClassOnly })),
});

// Every feature-like node (features, options, nested selections) by sourceKey.
function indexFeatures(entries) {
  const byKey = new Map();
  const walk = (node) => {
    if (Array.isArray(node)) return node.forEach(walk);
    if (!node || typeof node !== "object") return;
    if (typeof node.sourceKey === "string" && Array.isArray(node.passives)) byKey.set(node.sourceKey, node);
    for (const v of Object.values(node)) walk(v);
  };
  walk(entries);
  return byKey;
}

function ensurePassiveKeys(entries) {
  const walk = (node) => {
    if (Array.isArray(node)) return node.forEach(walk);
    if (!node || typeof node !== "object") return;
    if (Array.isArray(node.passives)) node.passives.forEach((p) => { if (!Array.isArray(p.proficiencies)) p.proficiencies = []; });
    for (const v of Object.values(node)) walk(v);
  };
  walk(entries);
}

export function applySheetPatches(fileName, entries) {
  const patch = patches[fileName] ?? {};
  const problems = [];

  for (const { classKey, feature } of patch.addFeatures ?? []) {
    const cls = entries.find((e) => e.classKey === classKey);
    if (!cls) { problems.push(`addFeatures: no class ${classKey}`); continue; }
    if (cls.features.some((f) => f.sourceKey === feature.sourceKey)) { problems.push(`addFeatures: ${feature.sourceKey} exists`); continue; }
    cls.features.push({ ...feature, uses: null, selection: null, options: [], actions: [],
      passives: (feature.passives ?? []).map(passiveShape), curationNote: feature.curationNote ?? null });
    cls.features.sort((a, b) => a.level - b.level);
  }

  const byKey = indexFeatures(entries);
  for (const [key, passives] of Object.entries(patch.addPassives ?? {})) {
    const f = byKey.get(key);
    if (!f) { problems.push(`addPassives: no feature ${key}`); continue; }
    if (f.kind && f.kind !== "GRANTED" && f.kind !== "OPTION") problems.push(`addPassives: ${key} is ${f.kind}; only GRANTED features reach the sheet`);
    f.passives.push(...passives.map(passiveShape));
  }

  // Spec "Known data issue": a SKILL BONUS of PROFICIENCY_BONUS becomes a
  // SKILL proficiency grant on the same passive.
  for (const key of patch.skillBonusToGrant ?? []) {
    const f = byKey.get(key);
    if (!f) { problems.push(`skillBonusToGrant: no feature ${key}`); continue; }
    let converted = 0;
    for (const p of f.passives) {
      const keep = [];
      for (const m of p.modifications) {
        if (m.targetType === "SKILL" && m.valueSource === "PROFICIENCY_BONUS" && m.type === "BONUS") {
          (p.proficiencies ??= []).push({ category: "SKILL", value: null, skill: m.skill, level: "FULL", firstClassOnly: false });
          converted++;
        } else keep.push(m);
      }
      p.modifications = keep;
    }
    if (!converted) problems.push(`skillBonusToGrant: ${key} has no SKILL/PROFICIENCY_BONUS modification`);
  }

  // Notes may also target a node without passives (a feat entry), so they
  // fall back to every node that has a sourceKey (Task 4 fix round 1).
  const anyByKey = new Map();
  const walkAll = (node) => {
    if (Array.isArray(node)) return node.forEach(walkAll);
    if (!node || typeof node !== "object") return;
    if (typeof node.sourceKey === "string" && !anyByKey.has(node.sourceKey)) anyByKey.set(node.sourceKey, node);
    for (const v of Object.values(node)) walkAll(v);
  };
  walkAll(entries);
  for (const [key, note] of Object.entries(patch.curationNotes ?? {})) {
    const f = byKey.get(key) ?? anyByKey.get(key);
    if (!f) problems.push(`curationNotes: no feature ${key}`); else f.curationNote = note;
  }

  if (fileName === "srd-subclasses.json") {
    const fields = patch.subclassFields ?? {};
    for (const key of Object.keys(fields)) if (!entries.some((e) => e.sourceKey === key)) problems.push(`subclassFields: no subclass ${key}`);
    for (const e of entries) e.spellcastingAbility = fields[e.sourceKey]?.spellcastingAbility ?? null;
  }

  ensurePassiveKeys(entries);
  return problems;
}
