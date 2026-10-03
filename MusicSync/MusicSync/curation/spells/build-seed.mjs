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
// Class lists (seed v3): each spell's `classes` are global class keys, sorted.
// class-lists.json is their ONLY source: the SRD 5.1 base class spell lists,
// authored as { "<class key>": { "<spell level>": ["<spell name>", ...] } }.
// The Open5e snapshot's own `classes` field (source/) is wider -- it folds
// subclass spells (domain, patron, circle) into the class -- so it only
// validates: for the seven classes it covers, every authored (class, spell)
// pair must be in it (the snapshot has no Paladin list). A pair the snapshot
// lacks needs an entry in class-lists.json's "exceptions"
// ([{ "class", "spell", "reason" }]). The build FAILS on an authored name that
// is not a seed spell or sits at another level, on a pair outside the
// snapshot's list without an exception, and on an exception nothing uses.
// A real build also rewrites the "Class lists" section at the end of report.md
// (compare.mjs writes the rest of that file; rerun this build after it).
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

// The global classes that have a spell list (GlobalClassSeeder's source keys).
const CLASS_KEYS = ["bard", "cleric", "druid", "paladin", "ranger", "sorcerer", "warlock", "wizard"];
const classProblems = [];
// The snapshot's wide lists: sourceKey -> Set of class keys.
const wideClasses = new Map(readJson(join(here, "source/open5e-srd-2014-spells.json"))
  .map((s) => [s.key, new Set((s.classes ?? []).map((c) => String(c.key).replace(/^srd_/, "")))]));
const wideClassKeys = new Set([...wideClasses.values()].flatMap((set) => [...set]));
for (const k of wideClassKeys) if (!CLASS_KEYS.includes(k)) classProblems.push(`unknown source class 'srd_${k}'`);
const { exceptions: classExceptions = [], ...classLists } = readJson(join(here, "class-lists.json"));
const pairKey = (cls, name) => `${cls}|${name.toLowerCase()}`;
const unusedExceptions = new Set(classExceptions.map((e) => pairKey(e.class, e.spell)));
for (const e of classExceptions) if (!e.reason) classProblems.push(`class-lists.json: exception ${e.class} / ${e.spell} has no reason`);
const authoredClasses = new Map(); // lower-cased spell name -> Set of class keys
const seedByName = new Map(current.spells.map((s) => [s.name.toLowerCase(), s]));
for (const [cls, byLevel] of Object.entries(classLists)) {
  if (!CLASS_KEYS.includes(cls)) { classProblems.push(`class-lists.json: unknown class '${cls}'`); continue; }
  for (const [level, names] of Object.entries(byLevel)) for (const name of names) {
    const spell = seedByName.get(name.toLowerCase());
    if (!spell) { classProblems.push(`class-lists.json: ${cls} spell '${name}' is not in the seed`); continue; }
    if (spell.level !== Number(level)) classProblems.push(`class-lists.json: ${cls} spell '${name}' is level ${spell.level}, listed at ${level}`);
    if (!authoredClasses.has(name.toLowerCase())) authoredClasses.set(name.toLowerCase(), new Set());
    if (authoredClasses.get(name.toLowerCase()).has(cls)) classProblems.push(`class-lists.json: ${cls} spell '${name}' is listed twice`);
    authoredClasses.get(name.toLowerCase()).add(cls);
    if (!wideClasses.has(spell.sourceKey)) classProblems.push(`${spell.name}: ${spell.sourceKey} is missing from the source snapshot`);
    else if (wideClassKeys.has(cls) && !wideClasses.get(spell.sourceKey).has(cls) && !unusedExceptions.delete(pairKey(cls, name)))
      classProblems.push(`class-lists.json: ${cls} spell '${name}' is not on the source's ${cls} list (add an exception with a reason if it is right)`);
  }
}
for (const e of classExceptions) if (unusedExceptions.has(pairKey(e.class, e.spell)))
  classProblems.push(`class-lists.json: exception ${e.class} / ${e.spell} is not needed (not listed, or the source has it)`);
const classesOf = (spell) => [...(authoredClasses.get(spell.name.toLowerCase()) ?? [])].sort();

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
    targetCount: v.targetCount ?? null, damages, upcastRows, sourceKey: key, classes: classesOf(old),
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
problems.push(...classProblems);

if (unresolved.length || problems.length) {
  console.error(`${unresolved.length} unresolved field(s), ${problems.length} problem(s):`);
  for (const u of [...unresolved, ...problems]) console.error("  " + u);
  process.exit(1);
}
const file = { version: current.version + 1, generatedAt: new Date().toISOString(), source: "open5e srd-2014, curated (two passes + owner rulings)", spells };

// The class-list section of report.md: replaced in place (everything from its
// heading to the end of the file), in the file's own line endings.
const classless = spells.filter((s) => s.classes.length === 0);
const CLASS_HEADING = "## Class lists";
function writeClassReport() {
  const reportPath = join(here, "report.md");
  const report = readFileSync(reportPath, "utf8");
  const eol = report.includes("\r\n") ? "\r\n" : "\n";
  const at = report.indexOf(CLASS_HEADING);
  const head = (at >= 0 ? report.slice(0, at) : report).replace(/\s+$/, "");
  const lines = [CLASS_HEADING, "",
    "Written by build-seed.mjs from class-lists.json (the SRD 5.1 base class spell lists), validated against the",
    "snapshot's wider `classes` field, which also carries subclass spells. Artificer has no list and gets no seeded spells.", "",
    "### Spells per class", ""];
  for (const k of CLASS_KEYS) {
    const seeded = spells.filter((s) => s.classes.includes(k));
    const perLevel = [...new Set(seeded.map((s) => s.level))].sort((x, y) => x - y)
      .map((l) => `${l}: ${seeded.filter((s) => s.level === l).length}`).join(", ");
    lines.push(`- ${k}: ${seeded.length} (by level -- ${perLevel})`);
  }
  lines.push("", "### Left out as subclass-only", "",
    "On the snapshot's list of the class, not on its base list.", "");
  for (const k of CLASS_KEYS.filter((c) => wideClassKeys.has(c))) {
    const out = spells.filter((s) => wideClasses.get(s.sourceKey).has(k) && !s.classes.includes(k));
    lines.push(`- ${k} (${out.length})${out.length ? ": " + out.map((s) => `${s.name} (${s.level})`).join(", ") : ""}`);
  }
  lines.push("", "### Exceptions", "", "On the base list although the snapshot's list of the class lacks it.", "",
    ...(classExceptions.length ? classExceptions.map((e) => `- ${e.class}: ${e.spell} -- ${e.reason}`) : ["None."]),
    "", "### Spells without a class", "",
    ...(classless.length ? classless.map((s) => `- ${s.name} (\`${s.sourceKey}\`, level ${s.level})`) : ["None: every seeded spell is on at least one class list."]));
  writeFileSync(reportPath, head + eol + eol + lines.join(eol) + eol);
}

if (dryRun) console.log(`OK: ${spells.length} spells would be written as version ${file.version} (${classless.length} without a class)`);
else if (outIdx >= 0) { writeFileSync(process.argv[outIdx + 1], JSON.stringify(file, null, 2) + "\n"); console.log(`wrote ${spells.length} spells to ${process.argv[outIdx + 1]}`); }
else {
  writeFileSync(seedPath, JSON.stringify(file, null, 2) + "\n");
  writeClassReport();
  console.log(`wrote ${spells.length} spells, version ${file.version} (${classless.length} without a class)`);
}
