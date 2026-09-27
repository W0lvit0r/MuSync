// Part 1, step 6 of the curation design: merge the two passes and the owner's
// rulings into musicsync-server/src/main/resources/seed/srd-spells.json.
//
// Per spell and field:
//   1. overrides.json (the owner's rulings, made concrete) wins;
//   2. otherwise the two passes must agree (compared the way compare.mjs
//      compares them), and pass 1's value is used;
//   3. otherwise the build FAILS and lists the unresolved fields -- it never
//      guesses.
// Name, description, higher-level text and material text are copied from the
// current seed file (they come verbatim from the snapshot). curationNote comes
// from notes.json when present (rewritten notes for overridden spells), else
// pass 1, else pass 2.
//
// Usage: node build-seed.mjs [--dry-run | --out <path>]
import { readFileSync, writeFileSync, readdirSync, existsSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const dryRun = process.argv.includes("--dry-run");
const outIdx = process.argv.indexOf("--out");
const seedPath = join(here, "../../musicsync-server/src/main/resources/seed/srd-spells.json");
const readJson = (p) => JSON.parse(readFileSync(p, "utf8"));

const current = readJson(seedPath);
const loadPass = (dir) => {
  const m = new Map();
  for (const f of readdirSync(join(here, dir)).filter((f) => /^batch-\d+\.json$/.test(f)))
    for (const s of readJson(join(here, dir, f)).spells) m.set(s.sourceKey, s.fields);
  return m;
};
const A = loadPass("pass1-opus");
const B = loadPass("pass2-opus");
const overrides = readJson(join(here, "overrides.json"));
const notes = existsSync(join(here, "notes.json")) ? readJson(join(here, "notes.json")) : {};

const UPCAST_COLS = ["dieAmount", "dieType", "flatDamage", "quantityOfCasts", "targetCount", "duration", "durationUnit", "areaSize", "concentration"];
function expandUpcast(rows, level, damages) {
  if (!Array.isArray(rows) || rows.length === 0 || level == null) return [];
  const [lo, hi] = level === 0 ? [2, 20] : [level + 1, 9];
  const cur = Object.fromEntries(UPCAST_COLS.map((c) => [c, null]));
  const base = (damages ?? []).find((d) => d.valueSource === "FLAT");
  if (base) { cur.dieAmount = base.amount; cur.dieType = base.die; }
  const out = [];
  for (let l = lo; l <= hi; l++) {
    for (const r of rows) if (r.level === l) for (const c of UPCAST_COLS) if (r[c] != null) cur[c] = r[c];
    out.push({ level: l, ...cur });
  }
  return out;
}
const damageKey = (d) => `${d.valueSource}|${d.die}|${d.amount}|${d.baseDamage ?? ""}|${d.damageType}|${d.abilityRef ?? ""}|${d.castQuantity ?? 1}`;
const same = (f, a, b) => {
  if (f === "upcastRows") return JSON.stringify(expandUpcast(a[f]?.value, a.level?.value, a.damages?.value)) === JSON.stringify(expandUpcast(b[f]?.value, b.level?.value, b.damages?.value));
  if (f === "damages") return JSON.stringify((a[f]?.value ?? []).map(damageKey).sort()) === JSON.stringify((b[f]?.value ?? []).map(damageKey).sort());
  return JSON.stringify(a[f]?.value ?? null) === JSON.stringify(b[f]?.value ?? null);
};

const FIELDS = ["level", "school", "castingTime", "castingTimeAmount", "rangeType", "rangeFeet", "areaOfEffectShape",
  "areaOfEffectSize", "areaOfEffectSize2", "verbalComponent", "somaticComponent", "materialComponent", "concentration",
  "ritual", "duration", "durationUnit", "attackRoll", "saveAbility", "targetCount", "damages", "upcastRows"];

const unresolved = [];
const spells = current.spells.map((old) => {
  const key = old.sourceKey;
  const a = A.get(key), b = B.get(key), o = overrides[key] ?? {};
  if (!a || !b) { unresolved.push(`${key}: missing from ${!a ? "pass 1" : "pass 2"}`); return old; }
  const v = {};
  for (const f of FIELDS) {
    if (f in o) v[f] = o[f];
    else if (same(f, a, b)) v[f] = a[f].value;
    else unresolved.push(`${old.name} / ${f}`);
  }
  const damages = (v.damages ?? []).map((d) => ({
    die: d.die ?? "NONE", amount: d.amount ?? 0, baseDamage: d.baseDamage ?? null, damageType: d.damageType ?? null,
    valueSource: d.valueSource ?? "FLAT", abilityRef: d.abilityRef ?? null, castQuantity: d.castQuantity ?? 1,
  }));
  const upcastRows = [...(v.upcastRows ?? [])].sort((x, y) => x.level - y.level)
    .map((r) => ({ level: r.level, ...Object.fromEntries(UPCAST_COLS.map((c) => [c, r[c] ?? null])) }));
  return {
    name: old.name, level: v.level, school: v.school, castingTime: v.castingTime, castingTimeAmount: v.castingTimeAmount,
    rangeType: v.rangeType, rangeFeet: v.rangeFeet ?? null, areaOfEffectShape: v.areaOfEffectShape,
    areaOfEffectSize: v.areaOfEffectSize ?? null, areaOfEffectSize2: v.areaOfEffectSize2 ?? null,
    verbalComponent: v.verbalComponent, somaticComponent: v.somaticComponent, materialComponent: v.materialComponent,
    materialDescription: old.materialDescription, concentration: v.concentration, ritual: v.ritual,
    duration: v.duration, durationUnit: v.durationUnit, description: old.description,
    higherLevelDescription: old.higherLevelDescription, attackRoll: v.attackRoll, saveAbility: v.saveAbility ?? null,
    targetCount: v.targetCount ?? null, damages, upcastRows, sourceKey: key,
    curationNote: notes[key] ?? a.curationNote?.value ?? b.curationNote?.value ?? null,
  };
});

// The same rules SrdSpellSeedFileTest enforces, checked before writing.
const problems = [];
for (const s of spells) {
  const [lo, hi] = s.level === 0 ? [2, 20] : [s.level + 1, 9];
  const seen = new Set();
  for (const r of s.upcastRows) {
    if (r.level < lo || r.level > hi) problems.push(`${s.name}: upcast level ${r.level} outside ${lo}-${hi}`);
    if (seen.has(r.level)) problems.push(`${s.name}: duplicate upcast level ${r.level}`);
    seen.add(r.level);
  }
  for (const d of s.damages) if (d.die === "NONE" && d.amount !== 0) problems.push(`${s.name}: NONE die with amount ${d.amount}`);
  if (s.rangeType === "RANGED" && s.rangeFeet == null) problems.push(`${s.name}: RANGED without rangeFeet`);
}

if (unresolved.length || problems.length) {
  console.error(`${unresolved.length} unresolved field(s), ${problems.length} problem(s):`);
  for (const u of [...unresolved, ...problems]) console.error("  " + u);
  process.exit(1);
}
const file = { version: current.version + 1, generatedAt: new Date().toISOString(), source: "open5e srd-2014, curated (two passes + owner rulings)", spells };
if (dryRun) console.log(`OK: ${spells.length} spells would be written as version ${file.version}`);
else if (outIdx >= 0) { writeFileSync(process.argv[outIdx + 1], JSON.stringify(file, null, 2) + "\n"); console.log(`wrote ${spells.length} spells to ${process.argv[outIdx + 1]}`); }
else { writeFileSync(seedPath, JSON.stringify(file, null, 2) + "\n"); console.log(`wrote ${spells.length} spells, version ${file.version}`); }
