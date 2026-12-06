// Structural check of one species pass file against EXTRACT.md and the
// service-layer rules a seeded tree must satisfy (FeatureTreeOperations,
// ActionPassiveRules): same leaves and features as the input in the same
// order, enum names, uses/selection/pick-count/action/effect rules.
// Usage: node validate.mjs <pass-file.json> [leafKey,leafKey,...]
import { readFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
// Optional: a comma-separated list of leaf keys (one batch) instead of all leaves.
const only = process.argv[3]?.split(",");
const input = JSON.parse(readFileSync(join(here, "input/species.json"), "utf8"))
  .filter((s) => s.role === "leaf" && (!only || only.includes(s.sourceKey)));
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
};
const errors = [];
const err = (where, msg) => errors.push(`${where}: ${msg}`);
const inE = (where, field, v, list, nullable = false) => {
  if (v === null || v === undefined ? !nullable : !list.includes(v)) err(where, `${field}=${JSON.stringify(v)} invalid`);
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
    if (!(r.level >= 1 && r.level <= 20) || r.level <= prev) err(w, `use row level ${r.level} invalid or not increasing`);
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
    if (a.useCost > 1 && !hasUses) err(aw, "useCost > 1 needs a feature with uses");
    if (a.attack) {
      inE(aw, "mainAbility", a.mainAbility, E.ability);
      if (!(a.range >= 0)) err(aw, "attack needs range >= 0");
      if (!(a.durationAmount >= 1)) err(aw, "attack needs durationAmount >= 1");
      inE(aw, "durationUnit", a.durationUnit, E.timeUnit);
      if ((a.damages ?? []).length > 2) err(aw, "at most 2 damages");
      for (const d of a.damages ?? []) {
        inE(aw, "die", d.die, E.die);
        inE(aw, "damageType", d.damageType, E.damageType);
        if (!(d.amount >= 0)) err(aw, "amount >= 0");
        let prev = 1;
        for (const r of d.scalingRows ?? []) {
          if (!(r.level >= 2 && r.level <= 20) || r.level <= prev) err(aw, `scaling row level ${r.level} invalid`);
          if (r.amount == null && r.die == null && r.flatDamage == null) err(aw, "scaling row sets nothing");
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
      const set = ["adjustableValue", "skill", "savingThrowAbility", "speedType", "senseType"].filter((k) => m[k] != null);
      if (set.length !== 1) err(pw, `exactly one modification target needed, got ${set}`);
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
      if (s.accessType === "LIMITED" && !(s.maxUses >= 1 && E.regainAt.includes(s.regainAt))) err(pw, "LIMITED needs maxUses >= 1 and regainAt");
      if (s.accessType === "PERMANENT" && (s.maxUses != null || s.regainAt != null)) err(pw, "PERMANENT has no maxUses/regainAt");
    }
  }
}

if (!Array.isArray(out.species)) { console.error("no species array"); process.exit(1); }
if (out.species.length !== input.length) err("file", `expected ${input.length} leaves, got ${out.species.length}`);
input.forEach((leaf, i) => {
  const s = out.species[i];
  if (!s || s.sourceKey !== leaf.sourceKey) return err(leaf.sourceKey, `missing or out of order (got ${s?.sourceKey})`);
  if (!Array.isArray(s.spellcastingAbilities)) err(leaf.sourceKey, "spellcastingAbilities must be an array");
  for (const a of s.spellcastingAbilities ?? []) inE(leaf.sourceKey, "spellcastingAbilities", a, E.ability);
  if ((s.features ?? []).length !== leaf.features.length) err(leaf.sourceKey, `expected ${leaf.features.length} features, got ${(s.features ?? []).length}`);
  leaf.features.forEach((fin, j) => {
    const f = s.features?.[j];
    const w = fin.sourceKey;
    if (!f || f.sourceKey !== fin.sourceKey) return err(w, `missing or out of order (got ${f?.sourceKey})`);
    if (!["GRANTED", "CHOICE"].includes(f.kind)) err(w, `kind ${f.kind}`);
    if (!fin.srd && !(typeof f.description === "string" && f.description.trim())) err(w, "non-SRD feature needs an authored description");
    if (fin.srd && f.description != null) err(w, "SRD feature description must be null (the script uses the SRD text)");
    if (typeof f.unsure !== "boolean") err(w, "unsure must be boolean");
    checkUses(w, f.uses);
    if (f.kind === "CHOICE") {
      if (f.uses) err(w, "a CHOICE has no uses");
      if ((f.actions ?? []).length || (f.passives ?? []).length) err(w, "a CHOICE carries no actions or passives itself");
      const sel = f.selection;
      if (!sel) return err(w, "CHOICE needs a selection");
      inE(w, "selection.type", sel.type, E.selectionType);
      const pc = sel.pickCounts ?? [];
      if (!pc.length) err(w, "CHOICE needs pickCounts");
      if (pc[0] && pc[0].level !== fin.level) err(w, `first pickCounts level ${pc[0].level} != feature level ${fin.level}`);
      let prevL = 0, prevP = 0;
      for (const r of pc) {
        if (!(r.level >= 1 && r.level <= 20) || r.level <= prevL || !(r.picks >= 1) || r.picks < prevP) err(w, `bad pickCounts row ${JSON.stringify(r)}`);
        prevL = r.level; prevP = r.picks;
      }
      if (sel.type === "PROFICIENCY") inE(w, "proficiencyCategory", sel.proficiencyCategory, E.profCategory);
      else if (sel.proficiencyCategory != null) err(w, "proficiencyCategory only on PROFICIENCY");
      if (sel.type === "ABILITY") {
        if (!(sel.abilities ?? []).length) err(w, "ABILITY needs abilities");
        for (const a of sel.abilities ?? []) inE(w, "abilities", a, E.ability);
        inE(w, "abilityPurpose", sel.abilityPurpose, E.purpose);
        const cap = (sel.abilities ?? []).length * (sel.allowRepeat ? 2 : 1);
        if (pc.some((r) => r.picks > cap)) err(w, "picks exceed abilities");
      } else if ((sel.abilities ?? []).length || sel.abilityPurpose || sel.allowRepeat) err(w, "ability fields only on ABILITY");
      if (sel.type === "SPELLS") { if (!(sel.spellLevel >= 0 && sel.spellLevel <= 9)) err(w, "SPELLS needs spellLevel 0-9"); }
      else if (sel.spellLevel != null) err(w, "spellLevel only on SPELLS");
      if (sel.type === "OPTIONS") {
        if (!(f.options ?? []).length) err(w, "OPTIONS choice needs options");
        const seen = new Set();
        for (const o of f.options ?? []) {
          const ow = `${w} option "${o.name}"`;
          if (!o.sourceKey?.startsWith(fin.sourceKey + ".")) err(ow, `option sourceKey must start with ${fin.sourceKey}.`);
          if (seen.has(o.sourceKey)) err(ow, "duplicate option sourceKey");
          seen.add(o.sourceKey);
          if (!o.name || !o.description) err(ow, "name and description required");
          checkUses(ow, o.uses);
          checkActions(ow, o.actions, !!o.uses);
          checkPassives(ow, o.passives);
        }
      } else if ((f.options ?? []).length) err(w, "options only on an OPTIONS choice");
    } else {
      if (f.selection) err(w, "selection only on CHOICE");
      if ((f.options ?? []).length) err(w, "options only on CHOICE");
      checkActions(w, f.actions, !!f.uses);
      checkPassives(w, f.passives);
    }
  });
});
if (errors.length) { console.log(`${errors.length} problem(s)`); errors.forEach((e) => console.log("  " + e)); process.exit(1); }
console.log(`OK (${out.species.length} species, ${out.species.reduce((n, s) => n + s.features.length, 0)} features)`);
