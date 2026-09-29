// Builds curation/subclasses/input/subclasses.json: the fixed list of the 44
// subclasses in scope (umbrella seeding spec inventory: 40 PHB 2014 + 4
// Artificer from Tasha's), with keys, PHB names and parent classes fixed here.
//
// Names are the PHB names verbatim: the PDF import links a character's
// subclass by exact name (subclasses spec D15), and D&D Beyond sheets print
// these names ("Life Domain", "The Fiend").
//
// The 12 SRD subclasses also get their feature list from the pinned Open5e
// snapshot: key, name, class level (the lowest level the SRD lists it at) and
// verbatim text. The other 32 get no feature list: the passes author it,
// with paraphrased text (spec D8), and every one goes to the owner (D9).
//
// Usage: node make-input.mjs
import { readFileSync, writeFileSync, mkdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const read = (f) => JSON.parse(readFileSync(join(here, "source", f), "utf8"));
const classes = read("open5e-srd-2014-CharacterClass.json");
const features = read("open5e-srd-2014-ClassFeature.json");
const items = read("open5e-srd-2014-ClassFeatureItem.json");

// Subclass Selection levels, as SubclassSelectionSeeder seeds them.
const SELECTION_LEVEL = { cleric: 1, sorcerer: 1, warlock: 1, druid: 2, wizard: 2, barbarian: 3, bard: 3, fighter: 3,
  monk: 3, paladin: 3, ranger: 3, rogue: 3, artificer: 3 };

const SUBCLASSES = {
  barbarian: ["Path of the Berserker", "Path of the Totem Warrior"],
  bard: ["College of Lore", "College of Valor"],
  cleric: ["Life Domain", "Knowledge Domain", "Light Domain", "Nature Domain", "Tempest Domain", "Trickery Domain", "War Domain"],
  druid: ["Circle of the Land", "Circle of the Moon"],
  fighter: ["Champion", "Battle Master", "Eldritch Knight"],
  monk: ["Way of the Open Hand", "Way of Shadow", "Way of the Four Elements"],
  paladin: ["Oath of Devotion", "Oath of the Ancients", "Oath of Vengeance"],
  ranger: ["Hunter", "Beast Master"],
  rogue: ["Thief", "Assassin", "Arcane Trickster"],
  sorcerer: ["Draconic Bloodline", "Wild Magic"],
  warlock: ["The Fiend", "The Archfey", "The Great Old One"],
  wizard: ["School of Evocation", "School of Abjuration", "School of Conjuration", "School of Divination",
    "School of Enchantment", "School of Illusion", "School of Necromancy", "School of Transmutation"],
  artificer: ["Alchemist", "Armorer", "Artillerist", "Battle Smith"],
};

const slug = (s) => s.toLowerCase().replace(/['’]/g, "").replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "");
const srdByName = new Map(classes.filter((c) => c.fields.subclass_of).map((c) => [c.fields.name, c]));

// Subclass spell lists unlock in tiers at fixed class levels. Each tier
// becomes its own feature at its own level, so the sheet (which grants a
// feature from its level on) never hands out 9th-level domain spells at 1st
// level. Names follow the PHB tables.
const SPELL_TIERS = { cleric: [1, 3, 5, 7, 9], paladin: [3, 5, 9, 13, 17], druid: [3, 5, 7, 9], warlock: [1, 3, 5, 7, 9] };
const SPELL_LIST_FEATURE = /Domain Spells|Oath Spells|Circle Spells|Expanded Spell List/;
const ordinal = (n) => (n === 1 ? "1st" : n === 2 ? "2nd" : n === 3 ? "3rd" : `${n}th`);

function splitSpellTiers(cls, feature) {
  const tiers = SPELL_TIERS[cls];
  if (!tiers || !SPELL_LIST_FEATURE.test(feature.name)) return [feature];
  const name = feature.name.replace(/\s*\(table\)\s*$/i, "");
  return tiers.map((level) => ({ ...feature, sourceKey: `${feature.sourceKey}-${level}`, name: `${name} (${ordinal(level)} level)`,
    level, unlockLevels: [level], tierOf: feature.sourceKey }));
}

// Third casters (seeding spec D5): their progression and their own
// known-spell rows, one per class level from 3 to 20 (budgets are looked up by
// exact level). PHB 2014 tables, identical for both except cantrips.
const THIRD_CASTER_SPELLS_KNOWN = { 3: 3, 4: 4, 5: 4, 6: 4, 7: 5, 8: 6, 9: 6, 10: 7, 11: 8, 12: 8, 13: 9, 14: 10,
  15: 10, 16: 11, 17: 11, 18: 11, 19: 12, 20: 13 };
const thirdCaster = (cantripsBefore10) => ({
  casterProgression: "THIRD",
  budgets: Object.entries(THIRD_CASTER_SPELLS_KNOWN).map(([level, known]) => ({
    level: Number(level), cantripsKnown: Number(level) < 10 ? cantripsBefore10 : cantripsBefore10 + 1, spellsKnown: known })),
});
const SPELLCASTING = { "eldritch-knight": thirdCaster(2), "arcane-trickster": thirdCaster(3) };

const entries = [];
for (const [cls, names] of Object.entries(SUBCLASSES)) {
  for (const name of names) {
    const key = slug(name);
    const srd = srdByName.get(name);
    const entry = { sourceKey: key, name, parentClass: cls, selectionLevel: SELECTION_LEVEL[cls], srd: !!srd,
      spellcasting: SPELLCASTING[key] ?? null, features: null };
    if (srd) {
      entry.features = features
        .filter((f) => f.fields.parent === srd.pk)
        .map((f) => {
          const levels = items.filter((i) => i.fields.parent === f.pk).map((i) => i.fields.level);
          return { sourceKey: `${key}.${slug(f.fields.name)}`, name: f.fields.name,
            level: levels.length ? Math.min(...levels) : null, unlockLevels: [...new Set(levels)].sort((a, b) => a - b),
            text: f.fields.desc };
        })
        .flatMap((f) => splitSpellTiers(cls, f))
        .sort((a, b) => (a.level ?? 99) - (b.level ?? 99));
      for (const f of entry.features) {
        if (f.level == null) throw new Error(`${f.sourceKey}: no level in the snapshot`);
        if (f.level < entry.selectionLevel) throw new Error(`${f.sourceKey}: level ${f.level} below the selection level`);
      }
    }
    entries.push(entry);
  }
}
if (entries.length !== 44) throw new Error(`expected 44 subclasses, got ${entries.length}`);
if (entries.filter((e) => e.srd).length !== 12) throw new Error("expected 12 SRD subclasses");
const keys = entries.map((e) => e.sourceKey);
if (new Set(keys).size !== keys.length) throw new Error("duplicate subclass key");

mkdirSync(join(here, "input"), { recursive: true });
writeFileSync(join(here, "input", "subclasses.json"), JSON.stringify(entries, null, 2) + "\n");
console.log(`${entries.length} subclasses (${entries.filter((e) => e.srd).length} SRD, ${entries.filter((e) => e.srd).reduce((n, e) => n + e.features.length, 0)} SRD features)`);
