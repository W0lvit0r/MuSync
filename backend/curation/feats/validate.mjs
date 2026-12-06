// Structural check of one feats pass file against EXTRACT.md and the feats
// spec (D5-D9): the batch's feats in input order, the D6 nesting shape, one
// pick-count row per Selection (D8), per-type Selection fields (D7),
// prerequisites (D9), plus the shared action/passive rules, which are
// re-used from the species validator's vocabulary.
// Usage: node validate.mjs <pass-file.json> [featKey,featKey,...]
import { readFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const only = process.argv[3]?.split(",");
const input = JSON.parse(readFileSync(join(here, "input/feats.json"), "utf8"))
  .filter((f) => !only || only.includes(f.sourceKey));
const out = JSON.parse(readFileSync(process.argv[2], "utf8"));

const E = {
  ability: ["STR", "DEX", "CON", "INT", "WIS", "CHA"],
  regainAt: ["LONG_REST", "SHORT_REST", "DAWN", "NEVER"],
  usesSource: ["FLAT", "ABILITY_MODIFIER", "PER_LEVEL"],
  selectionType: ["OPTIONS", "ABILITY", "SPELLS", "PROFICIENCY", "FEAT"],
  profCategory: ["ARMOR", "WEAPON", "TOOL", "SKILL", "LANGUAGE"],
  purpose: ["SCORE_INCREASE", "SPELLCASTING"],
  actionType: ["ACTION", "BONUS_ACTION", "REACTION", "FREE_ACTION"],
  timeUnit: ["SECONDS", "MINUTES", "HOURS", "DAYS", "ROUNDS"],
  die: ["NONE", "D4", "D6", "D8", "D10", "D12", "D20"],
  damageType: ["ACID", "BLUDGEONING", "COLD", "FIRE", "FORCE", "LIGHTNING", "NECROTIC", "PIERCING", "POISON", "PSYCHIC", "RADIANT", "SLASHING", "THUNDER", "HEALING"],
  targetType: ["ADJUSTABLE_VALUE", "SKILL", "SAVING_THROW", "SPEED", "SENSE"],
  adjustable: ["STRENGTH", "DEXTERITY", "CONSTITUTION", "INTELLIGENCE", "WISDOM", "CHARISMA", "ARMOR_CLASS", "INITIATIVE"],
  speedType: ["WALKING", "SWIMMING", "CLIMBING", "FLYING", "BURROWING"],
  senseType: ["DARKVISION", "BLINDSIGHT", "TREMORSENSE", "TRUESIGHT"],
  modType: ["BONUS", "SET_BASE", "OVERRIDE"],
  valueSource: ["FLAT", "ABILITY_MODIFIER", "PROFICIENCY_BONUS", "LEVEL"],
  condition: ["BLINDED", "CHARMED", "DEAFENED", "EXHAUSTION", "FRIGHTENED", "GRAPPLED", "INCAPACITATED", "INVISIBLE", "PARALYZED", "PETRIFIED", "POISONED", "PRONE", "RESTRAINED", "STUNNED", "UNCONSCIOUS"],
  condMode: ["APPLY", "IMMUNE", "ADVANTAGE_AGAINST"],
  access: ["PERMANENT", "LIMITED"],
  skills: ["Acrobatics", "Animal Handling", "Arcana", "Athletics", "Deception", "History", "Insight", "Intimidation", "Investigation", "Medicine", "Nature", "Perception", "Performance", "Persuasion", "Religion", "Sleight of Hand", "Stealth", "Survival"],
  classes: ["artificer", "barbarian", "bard", "cleric", "druid", "fighter", "monk", "paladin", "ranger", "rogue", "sorcerer", "warlock", "wizard"],
  prereqType: ["MIN_LEVEL", "MIN_ABILITY", "SPELLCASTING", "PROFICIENCY", "FEAT", "TEXT"],
  armor: ["HEAVY_ARMOR", "MEDIUM_ARMOR", "LIGHT_ARMOR", "SHIELDS"],
};
const errors = [];
const err = (w, m) => errors.push(`${w}: ${m}`);
const inE = (w, field, v, list, nullable = false) => {
  if (v === null || v === undefined ? !nullable : !list.includes(v)) err(w, `${field}=${JSON.stringify(v)} invalid`);
};
const keys = new Set();
const allFeatKeys = JSON.parse(readFileSync(join(here, "input/feats.json"), "utf8")).map((f) => f.sourceKey);
const checkKey = (w, key, prefix) => {
  if (typeof key !== "string" || !/^[a-z0-9.-]+$/.test(key) || key.length > 64) err(w, `bad sourceKey ${key}`);
  else if (!key.startsWith(prefix + ".")) err(w, `sourceKey ${key} must start with ${prefix}.`);
  if (keys.has(key)) err(w, `duplicate sourceKey ${key}`);
  keys.add(key);
};

function checkUses(w, u) {
  if (u == null) return;
  inE(w, "uses.source", u.source, E.usesSource);
  inE(w, "uses.regainAt", u.regainAt, E.regainAt);
  if (u.source === "FLAT" && !(u.flat >= 1)) err(w, "FLAT uses need flat >= 1");
  if (u.source === "ABILITY_MODIFIER") inE(w, "uses.ability", u.ability, E.ability);
  if (u.source === "PER_LEVEL" && !(u.perLevelMultiplier >= 1)) err(w, "PER_LEVEL needs perLevelMultiplier >= 1");
  let prev = 0;
  for (const r of u.rows ?? []) {
    if (!(r.level >= 1 && r.level <= 20) || r.level <= prev) err(w, `use row level ${r.level} invalid`);
    if (r.maxUses != null && r.maxUses < 1) err(w, "use row maxUses < 1");
    prev = r.level;
  }
}
function checkActions(w, actions, hasUses) {
  for (const a of actions ?? []) {
    const aw = `${w} action "${a.name}"`;
    if (!a.name || !a.description) err(aw, "name and description required");
    inE(aw, "actionType", a.actionType, E.actionType);
    if (!(a.useCost >= 1)) err(aw, "useCost >= 1");
    if (a.useCost > 1 && !hasUses) err(aw, "useCost > 1 needs uses");
    if (a.attack) {
      inE(aw, "mainAbility", a.mainAbility, E.ability);
      if (!(a.range >= 0)) err(aw, "attack needs range >= 0");
      if (!(a.durationAmount >= 1)) err(aw, "attack needs durationAmount >= 1");
      inE(aw, "durationUnit", a.durationUnit, E.timeUnit);
      if ((a.damages ?? []).length > 2) err(aw, "at most 2 damages");
      for (const d of a.damages ?? []) {
        inE(aw, "die", d.die, E.die);
        inE(aw, "damageType", d.damageType, E.damageType);
        let prev = 1;
        for (const r of d.scalingRows ?? []) {
          if (!(r.level >= 2 && r.level <= 20) || r.level <= prev) err(aw, `scaling row level ${r.level} invalid`);
          prev = r.level;
        }
      }
    } else if ((a.damages ?? []).length || a.mainAbility || a.range != null || a.durationAmount != null) {
      err(aw, "non-attack action carries attack fields or damages");
    }
  }
}
function checkPassives(w, passives) {
  for (const p of passives ?? []) {
    const pw = `${w} passive "${p.name}"`;
    if (!p.name || !p.description) err(pw, "name and description required");
    for (const m of p.modifications ?? []) {
      inE(pw, "targetType", m.targetType, E.targetType);
      const target = { ADJUSTABLE_VALUE: ["adjustableValue", E.adjustable], SKILL: ["skill", E.skills], SAVING_THROW: ["savingThrowAbility", E.ability], SPEED: ["speedType", E.speedType], SENSE: ["senseType", E.senseType] }[m.targetType];
      if (target) inE(pw, target[0], m[target[0]], target[1]);
      if (["adjustableValue", "skill", "savingThrowAbility", "speedType", "senseType"].filter((k) => m[k] != null).length !== 1) err(pw, "exactly one modification target");
      inE(pw, "type", m.type, E.modType);
      inE(pw, "valueSource", m.valueSource, E.valueSource);
      if (m.valueSource === "FLAT" && m.flatValue == null) err(pw, "FLAT needs flatValue");
      if (m.valueSource === "ABILITY_MODIFIER") inE(pw, "sourceAbility", m.sourceAbility, E.ability);
      if (!m.label) err(pw, "modification label required");
    }
    for (const c of p.conditions ?? []) { inE(pw, "condition", c.condition, E.condition); inE(pw, "mode", c.mode, E.condMode); }
    for (const s of p.spells ?? []) {
      if (!s.spellName) err(pw, "spellName required");
      inE(pw, "accessType", s.accessType, E.access);
      if (s.accessType === "LIMITED" && !(s.maxUses >= 1 && E.regainAt.includes(s.regainAt))) err(pw, "LIMITED needs maxUses and regainAt");
      if (s.accessType === "PERMANENT" && (s.maxUses != null || s.regainAt != null)) err(pw, "PERMANENT has no maxUses/regainAt");
    }
  }
}
// depth 0 = a feat's top-level part; depth 1 = a Selection nested in an option.
function checkPart(w, part, prefix, depth) {
  checkKey(w, part.sourceKey, prefix);
  if (!part.name || part.name.length > 120) err(w, "name required, <= 120 chars");
  if (!part.description?.trim()) err(w, "description required");
  if (depth === 1 && part.kind !== "CHOICE") err(w, "a nested part must be a Selection (D6)");
  if (part.kind === "CHOICE") {
    if (part.uses || (part.actions ?? []).length || (part.passives ?? []).length) err(w, "a Selection has no uses, actions or passives");
    const s = part.selection;
    if (!s) return err(w, "a CHOICE needs a selection");
    inE(w, "selection.type", s.type, E.selectionType);
    if (!(s.picks >= 1)) err(w, "picks >= 1");
    if (s.type === "PROFICIENCY") inE(w, "proficiencyCategory", s.proficiencyCategory, E.profCategory);
    else if (s.proficiencyCategory != null) err(w, "proficiencyCategory only on PROFICIENCY");
    if (s.type === "ABILITY") {
      if (!(s.abilities ?? []).length) err(w, "ABILITY needs abilities");
      for (const a of s.abilities ?? []) inE(w, "abilities", a, E.ability);
      inE(w, "abilityPurpose", s.abilityPurpose, E.purpose);
      if (s.picks > (s.abilities ?? []).length * (s.allowRepeat ? 2 : 1)) err(w, "picks exceed abilities");
    } else if ((s.abilities ?? []).length || s.abilityPurpose || s.allowRepeat) err(w, "ability fields only on ABILITY");
    if (s.type === "SPELLS") {
      if (!(s.spellLevel >= 0 && s.spellLevel <= 9)) err(w, "SPELLS needs spellLevel 0-9");
      inE(w, "spellClass", s.spellClass, E.classes, true);
    } else if (s.spellLevel != null || s.spellClass != null) err(w, "spell filter only on SPELLS");
    if (s.type === "OPTIONS") {
      if (!(part.options ?? []).length) err(w, "an OPTIONS Selection needs options");
      for (const o of part.options ?? []) {
        const ow = `${w} option "${o.name}"`;
        checkKey(ow, o.sourceKey, part.sourceKey);
        if (!o.name || !o.description) err(ow, "name and description required");
        checkUses(ow, o.uses);
        checkActions(ow, o.actions, !!o.uses);
        checkPassives(ow, o.passives);
        if ((o.selections ?? []).length && depth > 0) err(ow, "a nested Selection's options can't hold Selections (D6)");
        for (const nested of o.selections ?? []) checkPart(`${ow} > ${nested.name}`, nested, o.sourceKey, 1);
      }
    } else if ((part.options ?? []).length) err(w, "options only on an OPTIONS Selection");
  } else if (part.kind === "GRANTED") {
    if (part.selection || (part.options ?? []).length) err(w, "a GRANTED part has no selection or options");
    checkUses(w, part.uses);
    checkActions(w, part.actions, !!part.uses);
    checkPassives(w, part.passives);
  } else err(w, `kind ${part.kind}`);
}

if (!Array.isArray(out.feats)) { console.error("no feats array"); process.exit(1); }
if (out.feats.length !== input.length) err("file", `expected ${input.length} feats, got ${out.feats.length}`);
input.forEach((fin, i) => {
  const f = out.feats[i];
  const w = fin.sourceKey;
  if (!f || f.sourceKey !== fin.sourceKey) return err(w, `missing or out of order (got ${f?.sourceKey})`);
  if (typeof f.repeatable !== "boolean") err(w, "repeatable must be boolean");
  if (typeof f.unsure !== "boolean") err(w, "unsure must be boolean");
  if (!f.description?.trim()) err(w, "description required");
  for (const p of f.prerequisites ?? []) {
    inE(w, "prerequisite.type", p.type, E.prereqType);
    if (p.type === "MIN_LEVEL" && !(p.value >= 1 && p.value <= 20)) err(w, "MIN_LEVEL needs value 1-20");
    if (p.type === "MIN_ABILITY") {
      if (!(p.value >= 1 && p.value <= 30)) err(w, "MIN_ABILITY needs value");
      if (!(p.abilities ?? []).length) err(w, "MIN_ABILITY needs abilities");
      for (const a of p.abilities ?? []) inE(w, "prerequisite.abilities", a, E.ability);
    }
    if (p.type === "PROFICIENCY") {
      inE(w, "prerequisite.proficiencyCategory", p.proficiencyCategory, ["ARMOR", "WEAPON", "TOOL"]);
      if (!p.proficiencyValue) err(w, "PROFICIENCY needs proficiencyValue");
      if (p.proficiencyCategory === "ARMOR") inE(w, "prerequisite.proficiencyValue", p.proficiencyValue, E.armor);
    }
    if (p.type === "FEAT" && (!allFeatKeys.includes(p.requiredFeat) || p.requiredFeat === w)) err(w, `FEAT prerequisite ${p.requiredFeat} invalid`);
    if (p.type === "TEXT" && !p.text?.trim()) err(w, "TEXT prerequisite needs text");
  }
  if (!(f.parts ?? []).length) err(w, "a feat needs at least one part");
  for (const part of f.parts ?? []) checkPart(`${w} > ${part.name}`, part, w, 0);
});
if (errors.length) { console.log(`${errors.length} problem(s)`); errors.forEach((e) => console.log("  " + e)); process.exit(1); }
console.log(`OK (${out.feats.length} feats)`);
