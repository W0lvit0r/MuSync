// Structural check of one subclasses pass file against EXTRACT.md and the
// subclass rules (subclasses spec D6/D7, feats D7 for Selection fields), plus
// the shared feature-tree vocabulary checks, copied from the species
// validator. Spell grants must name real SRD spells (seeding spec D15).
// Usage: node validate.mjs <pass-file.json> [subclassKey,subclassKey,...]
import { readFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const only = process.argv[3]?.split(",");
const input = JSON.parse(readFileSync(join(here, "input/subclasses.json"), "utf8"))
  .filter((s) => !only || only.includes(s.sourceKey));
const out = JSON.parse(readFileSync(process.argv[2], "utf8"));
const SPELLS = new Set(JSON.parse(readFileSync(join(here, "../../musicsync-server/src/main/resources/seed/srd-spells.json"), "utf8"))
  .spells.map((s) => s.name.toLowerCase()));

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
  access: ["PERMANENT", "LIMITED", "ALWAYS_PREPARED", "EXPANDED_LIST"],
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
      if (s.accessType !== "LIMITED" && (s.maxUses != null || s.regainAt != null)) err(pw, `${s.accessType} has no maxUses/regainAt`);
      if (s.spellName && !SPELLS.has(s.spellName.toLowerCase())) err(pw, `spell "${s.spellName}" is not an SRD spell name (see srd-spells.json); name it in curationNote instead`);
    }
  }
}

const keys = new Set();
if (!Array.isArray(out.subclasses)) { console.error("no subclasses array"); process.exit(1); }
if (out.subclasses.length !== input.length) err("file", `expected ${input.length} subclasses, got ${out.subclasses.length}`);
input.forEach((sin, i) => {
  const s = out.subclasses[i];
  if (!s || s.sourceKey !== sin.sourceKey) return err(sin.sourceKey, `missing or out of order (got ${s?.sourceKey})`);
  const features = s.features ?? [];
  if (!features.length) err(sin.sourceKey, "a subclass needs features");
  if (sin.srd) {
    if (features.length !== sin.features.length) err(sin.sourceKey, `expected the ${sin.features.length} SRD features, got ${features.length}`);
    sin.features.forEach((fin, j) => {
      const f = features[j];
      if (!f || f.sourceKey !== fin.sourceKey) err(fin.sourceKey, `missing or out of order (got ${f?.sourceKey})`);
      else if (f.level !== fin.level || f.name !== fin.name) err(fin.sourceKey, "SRD feature name/level must match the input");
      else if (f.description != null) err(fin.sourceKey, "SRD feature description must be null");
    });
  }
  for (const f of features) {
    const w = f.sourceKey ?? `${sin.sourceKey}.?`;
    if (typeof f.sourceKey !== "string" || !f.sourceKey.startsWith(sin.sourceKey + ".") || !/^[a-z0-9.-]+$/.test(f.sourceKey) || f.sourceKey.length > 64) err(w, "bad sourceKey");
    if (keys.has(f.sourceKey)) err(w, "duplicate sourceKey");
    keys.add(f.sourceKey);
    if (!f.name || f.name.length > 120) err(w, "name required, <= 120 chars");
    if (!(Number.isInteger(f.level) && f.level >= sin.selectionLevel && f.level <= 20)) err(w, `level ${f.level} must be ${sin.selectionLevel}-20 (subclasses D6)`);
    if (!sin.srd && !f.description?.trim()) err(w, "non-SRD feature needs an authored description");
    if (typeof f.unsure !== "boolean") err(w, "unsure must be boolean");
    if (!["GRANTED", "CHOICE"].includes(f.kind)) err(w, `kind ${f.kind}`);
    checkUses(w, f.uses);
    if (f.kind === "CHOICE") {
      if (f.uses || (f.actions ?? []).length || (f.passives ?? []).length) err(w, "a CHOICE has no uses, actions or passives");
      const sel = f.selection;
      if (!sel) { err(w, "CHOICE needs a selection"); continue; }
      inE(w, "selection.type", sel.type, E.selectionType);
      const pc = sel.pickCounts ?? [];
      if (!pc.length || pc[0].level !== f.level) err(w, "first pickCounts row must sit at the feature's level");
      let pl = 0, pp = 0;
      for (const r of pc) { if (r.level <= pl || r.picks < Math.max(1, pp) || r.level > 20) err(w, `bad pickCounts row ${JSON.stringify(r)}`); pl = r.level; pp = r.picks; }
      if (sel.type === "PROFICIENCY") inE(w, "proficiencyCategory", sel.proficiencyCategory, E.profCategory);
      if (sel.type === "ABILITY") { if (!(sel.abilities ?? []).length) err(w, "ABILITY needs abilities"); inE(w, "abilityPurpose", sel.abilityPurpose, E.purpose); }
      if (sel.type === "SPELLS" && !(sel.spellLevel >= 0 && sel.spellLevel <= 9)) err(w, "SPELLS needs spellLevel");
      if (sel.type === "OPTIONS") {
        if (!(f.options ?? []).length) err(w, "OPTIONS needs options");
        for (const o of f.options ?? []) {
          const ow = `${w} option "${o.name}"`;
          if (!o.sourceKey?.startsWith(f.sourceKey + ".") || keys.has(o.sourceKey)) err(ow, "bad or duplicate option sourceKey");
          if ((o.sourceKey ?? "").length > 64) err(ow, "option sourceKey longer than 64 characters");
          keys.add(o.sourceKey);
          if (!o.name || !o.description) err(ow, "name and description required");
          checkUses(ow, o.uses); checkActions(ow, o.actions, !!o.uses); checkPassives(ow, o.passives);
        }
      } else if ((f.options ?? []).length) err(w, "options only on OPTIONS");
    } else {
      if (f.selection || (f.options ?? []).length) err(w, "selection/options only on CHOICE");
      checkActions(w, f.actions, !!f.uses);
      checkPassives(w, f.passives);
    }
  }
});
if (errors.length) { console.log(`${errors.length} problem(s)`); errors.forEach((e) => console.log("  " + e)); process.exit(1); }
console.log(`OK (${out.subclasses.length} subclasses, ${out.subclasses.reduce((n, s) => n + s.features.length, 0)} features)`);
