// Builds curation/classes/input/classes.json: the feature list of each of the
// 13 global classes (E6), with keys, names and class levels fixed here.
//
// Source: the same pinned Open5e snapshot the subclass curation uses
// (curation/subclasses/source, commit 4b314ad): CharacterClass, ClassFeature
// and ClassFeatureItem. For the 12 SRD classes:
//   - a "feature" whose items carry column values and whose text is only a
//     placeholder (Rages, Rage Damage, Ki Points, spell-slot columns) is a
//     class-table COLUMN, not a feature: it is passed along as `table`, so
//     the passes can turn it into use rows, scaling rows or pick counts;
//   - a real feature that also has a column (Sneak Attack, Martial Arts,
//     Unarmored Movement) keeps its text and gets its column as `table`;
//   - Equipment, Proficiencies, Hit Points and the Subclass Selection
//     features are excluded: other seeders own them (seeding spec D14);
//   - everything else is a feature at the lowest level the SRD lists it at,
//     with every level it improves at in `levels`, and verbatim text.
// The Artificer is not in the SRD: the passes author its feature list with
// paraphrased text (spec D8), and the owner reviews it (D9).
//
// Usage: node make-input.mjs
import { readFileSync, writeFileSync, mkdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const read = (f) => JSON.parse(readFileSync(join(here, "../subclasses/source", f), "utf8"));
const classes = read("open5e-srd-2014-CharacterClass.json").filter((c) => !c.fields.subclass_of);
const features = read("open5e-srd-2014-ClassFeature.json");
const items = read("open5e-srd-2014-ClassFeatureItem.json");

const CLASS_KEYS = ["artificer", "barbarian", "bard", "cleric", "druid", "fighter", "monk", "paladin", "ranger",
  "rogue", "sorcerer", "warlock", "wizard"];
// SubclassSelectionSeeder's features (subclasses spec D14): owned there.
const SUBCLASS_SELECTION = { barbarian: "Primal Path", bard: "Bard College", cleric: "Divine Domain", druid: "Druid Circle",
  fighter: "Martial Archetype", monk: "Monastic Tradition", paladin: "Sacred Oath", ranger: "Ranger Archetype",
  rogue: "Roguish Archetype", sorcerer: "Sorcerous Origin", warlock: "Otherworldly Patron", wizard: "Arcane Tradition" };
const EXCLUDED = new Set(["Equipment", "Proficiencies", "Hit Points"]);
const PLACEHOLDER_TEXT = 20; // column-only entries carry a ~13-character stub
// Snapshot errors, corrected against the SRD class tables: the Cleric and
// Warlock tables list Ability Score Improvement at 12 and 16 too, and Timeless
// Body is the Druid's 18th-level feature (the snapshot gives it no level).
const LEVEL_FIXES = { "druid.timeless-body": [18] };
const ASI_LEVELS = { fighter: [4, 6, 8, 12, 14, 16, 19], rogue: [4, 8, 10, 12, 16, 19] };
const ASI_DEFAULT = [4, 8, 12, 16, 19];
// The snapshot keeps the invocation catalogue as its own level-less
// "feature"; it is the option list of Eldritch Invocations.
// Mystic Arcanum is a different pick at each level (a 6th-, 7th-, 8th- and
// 9th-level spell): one feature per level, so each can hold its own SPELLS
// selection.
const SPLITS = { "warlock.mystic-arcanum": [[11, "6th"], [13, "7th"], [15, "8th"], [17, "9th"]] };
const OPTION_LISTS = { "warlock.eldritch-invocation-list": "warlock.eldritch-invocations" };

const slug = (s) => s.toLowerCase().replace(/['’]/g, "").replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "");
const levelsOf = (f) => [...new Set(items.filter((i) => i.fields.parent === f.pk).map((i) => i.fields.level))].sort((a, b) => a - b);
const columnOf = (f) => {
  const col = items.filter((i) => i.fields.parent === f.pk && i.fields.column_value != null)
    .sort((a, b) => a.fields.level - b.fields.level).map((i) => [i.fields.level, i.fields.column_value]);
  return col.length ? Object.fromEntries(col) : null;
};

const entries = CLASS_KEYS.map((key) => {
  const cls = classes.find((c) => c.pk === `srd_${key}`);
  // Ability Score Improvement is not curated: build-seed.mjs writes one
  // feature per level from `asiLevels` (same shape for every class).
  const asiLevels = ASI_LEVELS[key] ?? ASI_DEFAULT;
  if (!cls) return { classKey: key, srd: false, asiLevels, table: {}, features: null };
  const table = {};
  const out = [];
  const optionLists = {};
  for (const f of features.filter((x) => x.fields.parent === cls.pk)) {
    const name = f.fields.name;
    const column = columnOf(f);
    const isColumnOnly = column && f.fields.desc.length < PLACEHOLDER_TEXT;
    if (isColumnOnly) { table[name] = column; continue; }
    if (EXCLUDED.has(name) || name === SUBCLASS_SELECTION[key] || name === "Ability Score Improvement") continue;
    const sourceKey = `${key}.${slug(name)}`;
    if (OPTION_LISTS[sourceKey]) { optionLists[OPTION_LISTS[sourceKey]] = f.fields.desc; continue; }
    const levels = LEVEL_FIXES[sourceKey] ?? levelsOf(f);
    if (!levels.length) throw new Error(`${sourceKey} has no level`);
    if (SPLITS[sourceKey]) {
      for (const [level, nth] of SPLITS[sourceKey])
        out.push({ sourceKey: `${sourceKey}-${nth}`, name: `${name} (${nth} level)`, level, levels: [level], text: f.fields.desc });
      continue;
    }
    out.push({ sourceKey, name, level: levels[0], levels, text: f.fields.desc,
      ...(column ? { table: column } : {}) });
  }
  for (const [target, text] of Object.entries(optionLists)) {
    const f = out.find((x) => x.sourceKey === target);
    if (!f) throw new Error(`no feature ${target} for its option list`);
    f.optionsText = text;
  }
  out.sort((a, b) => a.level - b.level || a.name.localeCompare(b.name));
  return { classKey: key, srd: true, asiLevels, table, features: out };
});

const keys = entries.flatMap((e) => (e.features ?? []).map((f) => f.sourceKey));
if (new Set(keys).size !== keys.length) throw new Error("duplicate feature key");
if (entries.filter((e) => e.srd).length !== 12) throw new Error("expected 12 SRD classes");
mkdirSync(join(here, "input"), { recursive: true });
writeFileSync(join(here, "input", "classes.json"), JSON.stringify(entries, null, 2) + "\n");
console.log(`${entries.length} classes, ${keys.length} SRD features`);
for (const e of entries) console.log(`  ${e.classKey}: ${(e.features ?? []).length} features; table columns: ${Object.keys(e.table).join(", ")}`);
