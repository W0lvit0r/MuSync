// Field-by-field comparison of two curation passes (Part 1, step 4 of the
// curation design). A field is FLAGGED when:
//   - the two passes disagree, or
//   - either pass marked it unsure, or
//   - the passes agree but contradict Open5e's own structured data
//     (attack_roll, saving_throw_ability, damage_roll, damage_types,
//     casting_options) where Open5e has it.
// Everything else is accepted as-is.
//
// Upcast rows are compared after expanding carry-forward, so "a row at every
// level" and "a row only where something changes" count as the same answer.
//
// Usage:
//   node compare.mjs <passA-dir> <passB-dir> [batch-NN ...]  -> writes report.md
//   node compare.mjs <passA-dir> <passB-dir> --third <passC-dir> [batch-NN ...]
//     -> trial mode: also lists fields where A and B agree but C differs
//        (what an A+B-only run would have accepted silently).
import { readFileSync, writeFileSync, readdirSync, existsSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const args = process.argv.slice(2);
const thirdIdx = args.indexOf("--third");
const third = thirdIdx >= 0 ? args.splice(thirdIdx, 2)[1] : null;
const [dirA, dirB, ...batchArgs] = args;
const batches = batchArgs.length
  ? batchArgs
  : readdirSync(join(here, dirA)).filter((f) => /^batch-\d+\.json$/.test(f)).map((f) => f.replace(".json", ""));

const snapshot = Object.values(JSON.parse(readFileSync(join(here, "source/open5e-srd-2014-spells.json"), "utf8")));
const byKey = new Map(snapshot.map((s) => [s.key, s]));
const load = (dir, batch) => {
  const p = join(here, dir, `${batch}.json`);
  return existsSync(p) ? new Map(JSON.parse(readFileSync(p, "utf8")).spells.map((s) => [s.sourceKey, s.fields])) : null;
};

const UPCAST_COLS = ["dieAmount", "dieType", "flatDamage", "quantityOfCasts", "targetCount", "duration", "durationUnit", "areaSize", "concentration"];
// Effective values per level: carry-forward applied, and the dice seeded
// from the base FLAT damage row, so "dieType: null" (unchanged) and an
// explicit dieType equal to the base die compare as the same answer.
function expandUpcast(rows, spellLevel, damages) {
  if (!Array.isArray(rows) || rows.length === 0 || spellLevel == null) return [];
  const [lo, hi] = spellLevel === 0 ? [2, 20] : [spellLevel + 1, 9];
  const sorted = [...rows].sort((a, b) => a.level - b.level);
  const cur = Object.fromEntries(UPCAST_COLS.map((c) => [c, null]));
  const base = (damages ?? []).find((d) => d.valueSource === "FLAT");
  if (base) { cur.dieAmount = base.amount; cur.dieType = base.die; }
  const out = [];
  for (let lvl = lo; lvl <= hi; lvl++) {
    for (const r of sorted) if (r.level === lvl) for (const c of UPCAST_COLS) if (r[c] != null) cur[c] = r[c];
    out.push({ level: lvl, ...cur });
  }
  return out;
}
const damageKey = (d) => `${d.valueSource}|${d.die}|${d.amount}|${d.baseDamage ?? ""}|${d.damageType}|${d.abilityRef ?? ""}|${d.castQuantity ?? 1}`;
function normalize(field, value, fields) {
  if (field === "upcastRows") return JSON.stringify(expandUpcast(value, fields?.level?.value, fields?.damages?.value));
  if (field === "damages") return JSON.stringify((value ?? []).map(damageKey).sort());
  if (field === "curationNote") return "";
  return JSON.stringify(value ?? null);
}

// Open5e's structured opinion, per field, where it has one.
const DICE = /^(\d+)d(\d+)(?:\s*\+\s*(\d+))?$/;
function open5eOpinion(field, s) {
  switch (field) {
    case "attackRoll": return { has: true, value: !!s.attack_roll };
    case "saveAbility": {
      const m = { strength: "STR", dexterity: "DEX", constitution: "CON", intelligence: "INT", wisdom: "WIS", charisma: "CHA" };
      return { has: true, value: s.saving_throw_ability ? m[s.saving_throw_ability.toLowerCase()] ?? s.saving_throw_ability : null };
    }
    default: return { has: false };
  }
}
function open5eContradictions(fields, s) {
  const problems = [];
  for (const f of ["attackRoll", "saveAbility"]) {
    const o = open5eOpinion(f, s);
    if (o.has && JSON.stringify(o.value) !== JSON.stringify(fields[f]?.value ?? null)) problems.push({ field: f, open5e: o.value });
  }
  const base = (fields.damages?.value ?? []).find((d) => d.valueSource === "FLAT");
  const m = DICE.exec((s.damage_roll || "").trim());
  if (m) {
    if (!base || base.amount !== Number(m[1]) || base.die !== `D${m[2]}`) problems.push({ field: "damages", open5e: `damage_roll ${s.damage_roll}` });
  }
  const types = (s.damage_types ?? []).map((t) => t.toUpperCase());
  const flat = (fields.damages?.value ?? []).filter((d) => d.valueSource === "FLAT" && d.damageType && d.damageType !== "HEALING");
  for (const d of flat) if (types.length && !types.includes(d.damageType)) problems.push({ field: "damages", open5e: `damage_types ${JSON.stringify(s.damage_types)}` });
  if (types.length > 1 && flat.some((d) => d.damageType)) problems.push({ field: "damages", open5e: `damage_types is a choice of ${types.length}; a fixed type was chosen` });
  const expanded = expandUpcast(fields.upcastRows?.value, fields.level?.value, fields.damages?.value);
  for (const opt of s.casting_options ?? []) {
    const lm = /^(?:slot|player)_level_(\d+)$/.exec(opt.type);
    if (!lm) continue;
    const row = expanded.find((r) => r.level === Number(lm[1]));
    const dm = DICE.exec((opt.damage_roll || "").trim());
    if (dm && row && (row.dieAmount ?? base?.amount) !== Number(dm[1])) {
      problems.push({ field: "upcastRows", open5e: `level ${lm[1]} damage_roll ${opt.damage_roll}` });
      break;
    }
    if (opt.target_count != null && row && row.targetCount != null && row.targetCount !== opt.target_count) {
      problems.push({ field: "upcastRows", open5e: `level ${lm[1]} target_count ${opt.target_count}` });
      break;
    }
  }
  return problems;
}

const FIELDS = ["level", "school", "castingTime", "castingTimeAmount", "rangeType", "rangeFeet", "areaOfEffectShape",
  "areaOfEffectSize", "areaOfEffectSize2", "verbalComponent", "somaticComponent", "materialComponent", "concentration",
  "ritual", "duration", "durationUnit", "attackRoll", "saveAbility", "targetCount", "damages", "upcastRows"];

const flagged = [];
const silentByThird = [];
let fieldCount = 0;
for (const batch of batches) {
  const A = load(dirA, batch), B = load(dirB, batch), C = third ? load(third, batch) : null;
  if (!A || !B) { console.error(`${batch}: missing ${!A ? dirA : dirB}, skipped`); continue; }
  for (const [key, fa] of A) {
    const fb = B.get(key);
    const s = byKey.get(key);
    const o5 = open5eContradictions(fa, s);
    for (const f of FIELDS) {
      fieldCount++;
      const na = normalize(f, fa[f]?.value, fa), nb = normalize(f, fb?.[f]?.value, fb);
      const reasons = [];
      if (na !== nb) reasons.push("passes disagree");
      if (fa[f]?.unsure || fb?.[f]?.unsure) reasons.push("marked unsure");
      if (na === nb) for (const p of o5.filter((p) => p.field === f)) reasons.push(`contradicts Open5e (${p.open5e})`);
      if (reasons.length) flagged.push({ batch, key, name: s.name, field: f, reasons, a: fa[f], b: fb?.[f], noteA: fa.curationNote?.value, noteB: fb?.curationNote?.value });
      if (C && na === nb && !reasons.length) {
        const fc = C.get(key);
        if (normalize(f, fc?.[f]?.value, fc) !== na) silentByThird.push({ key, name: s.name, field: f, ab: fa[f]?.value, c: fc?.[f]?.value, cEvidence: fc?.[f]?.evidence, noteC: fc?.curationNote?.value });
      }
    }
  }
}

const show = (c) => (c ? `\`${JSON.stringify(c.value)}\`${c.unsure ? " (unsure)" : ""}${c.evidence ? ` — "${c.evidence}"` : ""}` : "_missing_");
let md = `# Curation report: ${dirA} vs ${dirB}\n\n${flagged.length} of ${fieldCount} fields flagged (${batches.join(", ")}).\n`;
let last = null;
for (const x of flagged) {
  if (x.key !== last) {
    md += `\n## ${x.name} (\`${x.key}\`)\n`;
    if (x.noteA) md += `- note A: ${x.noteA}\n`;
    if (x.noteB) md += `- note B: ${x.noteB}\n`;
    last = x.key;
  }
  md += `- **${x.field}**: ${x.reasons.join("; ")}\n  - A: ${show(x.a)}\n  - B: ${show(x.b)}\n`;
}
if (third) {
  md += `\n# Silent under ${dirA}+${dirB}, but ${third} differs\n\n${silentByThird.length} field(s).\n`;
  for (const x of silentByThird) md += `\n- **${x.name} / ${x.field}**\n  - A=B: \`${JSON.stringify(x.ab)}\`\n  - C: \`${JSON.stringify(x.c)}\`${x.cEvidence ? ` — "${x.cEvidence}"` : ""}\n${x.noteC ? `  - C note: ${x.noteC}\n` : ""}`;
}
const outName = third ? `report-trial-${batches.join("_")}.md` : "report.md";
writeFileSync(join(here, outName), md);
console.log(JSON.stringify({ fields: fieldCount, flagged: flagged.length, silentByThird: third ? silentByThird.length : undefined, report: outName }));
