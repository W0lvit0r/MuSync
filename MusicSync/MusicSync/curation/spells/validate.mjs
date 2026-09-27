// Structural check of one pass's batch file against EXTRACT.md: every input
// spell present once and in order, all 22 field keys, enum names, legal
// upcast levels, no duplicate levels, evidence on non-null values.
// Usage: node validate.mjs <input/batch-NN.json> <passdir/batch-NN.json>
import { readFileSync } from "node:fs";

const [inputPath, outPath] = process.argv.slice(2);
const input = JSON.parse(readFileSync(inputPath, "utf8"));
const out = JSON.parse(readFileSync(outPath, "utf8"));
const E = {
  school: ["ABJURATION","CONJURATION","DIVINATION","ENCHANTMENT","EVOCATION","ILLUSION","NECROMANCY","TRANSMUTATION"],
  castingTime: ["ACTION","BONUS_ACTION","REACTION","MINUTE","HOUR"],
  rangeType: ["SELF","TOUCH","SIGHT","UNLIMITED","RANGED"],
  areaOfEffectShape: ["NONE","CONE","CUBE","CYLINDER","LINE","SPHERE"],
  durationUnit: ["INSTANTANEOUS","ROUND","MINUTE","HOUR","DAY","UNTIL_DISPELLED"],
  die: ["D4","D6","D8","D10","D12","D20"],
  damageType: ["ACID","BLUDGEONING","COLD","FIRE","FORCE","LIGHTNING","NECROTIC","PIERCING","POISON","PSYCHIC","RADIANT","SLASHING","THUNDER","HEALING"],
  valueSource: ["FLAT","ABILITY_MODIFIER","PROFICIENCY_BONUS"],
  ability: ["STR","DEX","CON","INT","WIS","CHA"],
};
const KEYS = ["level","school","castingTime","castingTimeAmount","rangeType","rangeFeet","areaOfEffectShape",
  "areaOfEffectSize","areaOfEffectSize2","verbalComponent","somaticComponent","materialComponent","concentration",
  "ritual","duration","durationUnit","attackRoll","saveAbility","targetCount","damages","upcastRows","curationNote"];
const errors = [];
const err = (s, m) => errors.push(`${s}: ${m}`);
const inEnum = (s, f, v, list, nullable) => { if (v === null ? !nullable : !list.includes(v)) err(s, `${f}=${JSON.stringify(v)} not in enum`); };

if (!Array.isArray(out.spells)) { console.error("no spells array"); process.exit(1); }
if (out.spells.length !== input.length) err("batch", `expected ${input.length} spells, got ${out.spells.length}`);
input.forEach((inSpell, i) => {
  const sp = out.spells[i];
  const s = inSpell.sourceKey;
  if (!sp || sp.sourceKey !== s) return err(s, `missing or out of order (got ${sp?.sourceKey})`);
  const f = sp.fields ?? {};
  const extra = Object.keys(f).filter((k) => !KEYS.includes(k));
  if (extra.length) err(s, `extra keys ${extra}`);
  for (const k of KEYS) {
    const c = f[k];
    if (!c || !("value" in c) || typeof c.unsure !== "boolean") { err(s, `${k} malformed`); continue; }
    const empty = c.value === null || c.value === false || (Array.isArray(c.value) && c.value.length === 0);
    if (!empty && !c.evidence && !["curationNote","ritual","concentration","verbalComponent","somaticComponent","materialComponent","attackRoll"].includes(k)
        && !(k === "castingTimeAmount" || k === "duration" || k === "areaOfEffectShape"))
      err(s, `${k} has a value but no evidence`);
  }
  const v = (k) => f[k]?.value;
  inEnum(s, "school", v("school"), E.school);
  inEnum(s, "castingTime", v("castingTime"), E.castingTime);
  inEnum(s, "rangeType", v("rangeType"), E.rangeType);
  inEnum(s, "areaOfEffectShape", v("areaOfEffectShape"), E.areaOfEffectShape);
  inEnum(s, "durationUnit", v("durationUnit"), E.durationUnit);
  inEnum(s, "saveAbility", v("saveAbility"), E.ability, true);
  if (v("rangeType") === "RANGED" && !Number.isInteger(v("rangeFeet"))) err(s, "RANGED without rangeFeet");
  if (v("rangeType") !== "RANGED" && v("rangeFeet") !== null) err(s, "rangeFeet set on non-RANGED");
  for (const d of v("damages") ?? []) {
    inEnum(s, "damages.valueSource", d.valueSource, E.valueSource);
    if (d.valueSource === "FLAT") { inEnum(s, "damages.die", d.die, E.die); if (!(d.amount >= 1)) err(s, "FLAT row amount < 1"); }
    inEnum(s, "damages.damageType", d.damageType, E.damageType, true);
    if (d.valueSource === "ABILITY_MODIFIER") inEnum(s, "damages.abilityRef", d.abilityRef, E.ability);
  }
  const lvl = v("level");
  const [lo, hi] = lvl === 0 ? [2, 20] : [lvl + 1, 9];
  const seen = new Set();
  for (const r of v("upcastRows") ?? []) {
    if (!(r.level >= lo && r.level <= hi)) err(s, `upcast level ${r.level} outside ${lo}-${hi}`);
    if (seen.has(r.level)) err(s, `duplicate upcast level ${r.level}`);
    seen.add(r.level);
    if (r.dieType !== null && r.dieType !== undefined) inEnum(s, "upcast.dieType", r.dieType, E.die);
    for (const [k, x] of Object.entries(r)) if (x === 0 && k !== "level") err(s, `upcast ${r.level}.${k} is 0 (null means unchanged)`);
  }
});
if (errors.length) { console.log(`${outPath}: ${errors.length} problem(s)`); errors.forEach((e) => console.log("  " + e)); process.exit(1); }
console.log(`${outPath}: OK (${out.spells.length} spells)`);
