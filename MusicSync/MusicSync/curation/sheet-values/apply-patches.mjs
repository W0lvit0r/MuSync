// Applies curation/sheet-values/patches.json (derived-sheet-values plan,
// Task 4 / amendments A7-A9) to a seed file's entries, in place, just
// before a build-seed.mjs writes it. Every build calls it, so a rebuild
// never loses the grants. Also guarantees the keys the Java seeders now
// require: `proficiencies` on every passive, `spellcastingAbility` on every
// subclass entry, and (character creation B1) the five PROFICIENCY choice
// keys on every class / species / subclass Selection. A patch that targets a
// key the file doesn't have FAILS the build -- never guess (same rule as
// every other curation step).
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

// Character creation B2: keys every class / species / subclass seed
// Selection carries (the feat file has its own Selection shape).
const SELECTION_DEFAULTS = { allowedValues: [], allowedSkills: [], proficiencyLevel: null, classScope: null, requiresProficiency: false };
const PROFICIENCY_FIELDS = Object.keys(SELECTION_DEFAULTS);

const ensureKeys = (selection) => {
  for (const [k, v] of Object.entries(SELECTION_DEFAULTS)) if (!(k in selection)) selection[k] = Array.isArray(v) ? [] : v;
};

function ensureSelectionKeys(entries) {
  const walk = (node) => {
    if (Array.isArray(node)) return node.forEach(walk);
    if (!node || typeof node !== "object") return;
    if (node.selection && typeof node.selection === "object") ensureKeys(node.selection);
    for (const v of Object.values(node)) walk(v);
  };
  walk(entries);
}

// The Selection of an addChoices / toChoice patch, in the key order of the
// file it goes into: only the class file's Selection has `spellClass` (the
// species record has no such component, and the seed mappers are strict).
const choiceSelection = (fileName, s) => ({ type: s.type, proficiencyCategory: s.proficiencyCategory ?? null,
  abilities: s.abilities ?? [], abilityPurpose: s.abilityPurpose ?? null, allowRepeat: !!s.allowRepeat, spellLevel: null,
  ...(fileName === "srd-class-features.json" ? { spellClass: null } : {}),
  pickCounts: s.pickCounts.map((r) => ({ level: r.level, picks: r.picks })),
  allowedValues: s.allowedValues ?? [], allowedSkills: s.allowedSkills ?? [],
  proficiencyLevel: s.proficiencyLevel ?? null, classScope: s.classScope ?? null, requiresProficiency: !!s.requiresProficiency });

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

  // B1: a whole new PROFICIENCY choice on a class (its skill, tool and
  // instrument picks). B2a: also on a species, and ABILITY choices (the
  // Half-Elf's two free +1).
  for (const { classKey, speciesKey, feature } of patch.addChoices ?? []) {
    const owner = classKey !== undefined ? entries.find((e) => e.classKey === classKey)
      : entries.find((e) => e.sourceKey === speciesKey);
    if (!owner) { problems.push(`addChoices: no ${classKey !== undefined ? `class ${classKey}` : `species ${speciesKey}`}`); continue; }
    if (owner.features.some((f) => f.sourceKey === feature.sourceKey)) { problems.push(`addChoices: ${feature.sourceKey} exists`); continue; }
    const s = feature.selection;
    if ((s?.type !== "PROFICIENCY" && s?.type !== "ABILITY") || !s.pickCounts?.length) {
      problems.push(`addChoices: ${feature.sourceKey} needs a PROFICIENCY or ABILITY selection with pickCounts`); continue;
    }
    if (s.type === "ABILITY" && (!s.abilities?.length || !s.abilityPurpose)) {
      problems.push(`addChoices: ${feature.sourceKey} needs abilities and an abilityPurpose`); continue;
    }
    owner.features.push({ sourceKey: feature.sourceKey, name: feature.name, level: feature.level, kind: "CHOICE",
      description: feature.description, uses: null, selection: choiceSelection(fileName, s), options: [],
      actions: [], passives: [], curationNote: feature.curationNote ?? null });
    owner.features.sort((a, b) => a.level - b.level);
  }

  const byKey = indexFeatures(entries);

  // B1: a GRANTED text feature becomes a PROFICIENCY choice in place (same
  // source key, so the seeded row keeps its id).
  for (const [key, change] of Object.entries(patch.toChoice ?? {})) {
    const f = byKey.get(key);
    if (!f) { problems.push(`toChoice: no feature ${key}`); continue; }
    if (f.kind !== "GRANTED" || f.uses || f.actions.length || f.passives.length) {
      problems.push(`toChoice: ${key} must be a GRANTED feature without uses, actions or passives`); continue;
    }
    f.kind = "CHOICE";
    f.selection = choiceSelection(fileName, change.selection);
    if (change.curationNote !== undefined) f.curationNote = change.curationNote;
  }

  for (const [key, fields] of Object.entries(patch.selectionFields ?? {})) {
    const f = byKey.get(key);
    if (!f) { problems.push(`selectionFields: no feature ${key}`); continue; }
    if (f.kind !== "CHOICE" || f.selection?.type !== "PROFICIENCY") { problems.push(`selectionFields: ${key} is not a PROFICIENCY choice`); continue; }
    for (const k of Object.keys(fields)) if (!PROFICIENCY_FIELDS.includes(k)) problems.push(`selectionFields: ${key} has unknown field ${k}`);
    ensureKeys(f.selection); // first, so the five keys keep one order in the file
    Object.assign(f.selection, fields);
  }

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
  if (fileName !== "srd-feats.json") ensureSelectionKeys(entries);
  return problems;
}
