// Builds curation/species/input/species.json: one work item per species, with
// everything deterministic already fixed so the two passes only fill in
// mechanics and stay comparable feature by feature.
//
// Fixed here (never by a pass):
//   - the species list, parents and leaves, source keys, names, sizes and
//     creature type (umbrella spec inventory: 4 parents + 15 leaves);
//   - which trait becomes which feature (its sourceKey, name and level);
//   - SRD wording: species descriptions and trait text, verbatim from the
//     pinned Open5e snapshot.
// Parents own nothing (species spec D3), so every leaf under a parent gets
// its parent's traits plus its own, keyed under the leaf
// ("hill-dwarf.darkvision"): feature source keys are unique across every
// feature. Age, Alignment and Size are flavour: they go into the species
// description, not into features. Ability Score Increase stays a text
// feature (spec D20): nothing may double-count imported ability scores.
//
// Non-SRD entries (spec D8) get a trait skeleton here; the passes author
// their paraphrased descriptions and mechanics, and every one of them is
// flagged for owner review (D9).
//
// Usage: node make-input.mjs
import { readFileSync, writeFileSync, mkdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const read = (f) => JSON.parse(readFileSync(join(here, "source", f), "utf8"));
const species = new Map(read("open5e-srd-2014-Species.json").map((s) => [s.pk, s.fields]));
const traits = read("open5e-srd-2014-SpeciesTrait.json").map((t) => ({ key: t.pk, ...t.fields }));
const traitsOf = (pk) => traits.filter((t) => t.parent === pk);

const FLAVOUR = new Set(["Age", "Alignment", "Size"]);
const slug = (s) => s.toLowerCase().replace(/['’]/g, "").replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "");
const short = (pk) => pk.replace(/^srd_/, "");

// Traits split into several features because their parts unlock at
// different total character levels.
const SPLITS = {
  "Infernal Legacy": [
    { suffix: "infernal-legacy", name: "Infernal Legacy", level: 1, part: "the thaumaturgy cantrip (level 1)" },
    { suffix: "infernal-legacy-hellish-rebuke", name: "Infernal Legacy: Hellish Rebuke", level: 3, part: "hellish rebuke as a 2nd-level spell once per long rest (from level 3)" },
    { suffix: "infernal-legacy-darkness", name: "Infernal Legacy: Darkness", level: 5, part: "darkness once per long rest (from level 5)" },
  ],
  "Drow Magic": [
    { suffix: "drow-magic", name: "Drow Magic", level: 1, part: "the dancing lights cantrip (level 1)" },
    { suffix: "drow-magic-faerie-fire", name: "Drow Magic: Faerie Fire", level: 3, part: "faerie fire once per long rest (from level 3)" },
    { suffix: "drow-magic-darkness", name: "Drow Magic: Darkness", level: 5, part: "darkness once per long rest (from level 5)" },
  ],
};

function featuresFrom(leafKey, traitList, srd) {
  const out = [];
  for (const t of traitList) {
    if (FLAVOUR.has(t.name) || t.name === "Draconic Ancestry table") continue;
    const split = SPLITS[t.name];
    const parts = split ?? [{ suffix: slug(t.name), name: t.name, level: 1 }];
    for (const p of parts) {
      out.push({
        sourceKey: `${leafKey}.${p.suffix}`,
        name: p.name,
        level: p.level,
        srd,
        text: t.desc ?? null,
        ...(p.part ? { covers: p.part } : {}),
      });
    }
  }
  return out;
}

// Non-SRD trait skeletons (PHB 2014 subraces and Variant Human, spec D8/D19).
// Names only: the passes author paraphrased descriptions and mechanics.
const NON_SRD = {
  "mountain-dwarf": { parent: "srd_dwarf", name: "Mountain Dwarf", traits: ["Ability Score Increase", "Dwarven Armor Training"] },
  "wood-elf": { parent: "srd_elf", name: "Wood Elf", traits: ["Ability Score Increase", "Elf Weapon Training", "Fleet of Foot", "Mask of the Wild"] },
  "drow": { parent: "srd_elf", name: "Drow", traits: ["Ability Score Increase", "Superior Darkvision", "Sunlight Sensitivity", "Drow Magic", "Drow Weapon Training"] },
  "stout-halfling": { parent: "srd_halfling", name: "Stout Halfling", traits: ["Ability Score Increase", "Stout Resilience"] },
  "forest-gnome": { parent: "srd_gnome", name: "Forest Gnome", traits: ["Ability Score Increase", "Natural Illusionist", "Speak with Small Beasts"] },
  // Variant Human replaces only Human's Ability Score Increase; its Speed and
  // Languages are Human's SRD traits, reused verbatim (base, not parent: it
  // is a top-level leaf, not a subspecies of Human).
  "variant-human": { parent: null, base: "srd_human", name: "Variant Human", traits: ["Ability Score Increase", "Skills", "Feat"] },
};

// An inherited trait that a subrace trait replaces (it would otherwise show
// twice with conflicting values): Superior Darkvision replaces Darkvision,
// Fleet of Foot replaces the 30-foot Speed.
const SUPERSEDED = { drow: ["darkvision"], "wood-elf": ["speed"], "variant-human": ["ability-score-increase"] };

function flavourText(pk) {
  return traitsOf(pk).filter((t) => FLAVOUR.has(t.name)).map((t) => `${t.name}. ${t.desc}`).join("\n\n");
}
function sizeOf(pk) {
  const t = traitsOf(pk).find((x) => x.name === "Size");
  const m = t && /your size is (\w+)/i.exec(t.desc);
  return m ? [m[1].toUpperCase()] : null;
}
function describe(pk, parentPk) {
  const own = species.get(pk).desc;
  const flavour = flavourText(parentPk ?? pk) || flavourText(pk);
  return [parentPk ? species.get(parentPk).desc : null, own, flavour].filter(Boolean).join("\n\n");
}

const items = [];
const parents = [...species.entries()].filter(([pk]) => [...species.values()].some((s) => s.subspecies_of === pk));
for (const [pk, s] of parents) {
  items.push({ sourceKey: short(pk), name: s.name, role: "parent", srd: true, parentSourceKey: null,
    description: describe(pk, null), sizes: sizeOf(pk), creatureType: "HUMANOID", features: [] });
}
for (const [pk, s] of species) {
  if (parents.some(([p]) => p === pk)) continue;
  const parentPk = s.subspecies_of;
  const key = short(pk);
  items.push({
    sourceKey: key, name: s.name, role: "leaf", srd: true, parentSourceKey: parentPk ? short(parentPk) : null,
    description: describe(pk, parentPk), sizes: sizeOf(parentPk ?? pk), creatureType: "HUMANOID",
    features: [...(parentPk ? featuresFrom(key, traitsOf(parentPk), true) : []), ...featuresFrom(key, traitsOf(pk), true)],
  });
}
for (const [key, n] of Object.entries(NON_SRD)) {
  const parentPk = n.parent;
  const inheritFrom = parentPk ?? n.base;
  const inherited = (inheritFrom ? featuresFrom(key, traitsOf(inheritFrom), true) : [])
    .filter((f) => !(SUPERSEDED[key] ?? []).includes(f.sourceKey.split(".")[1]));
  const own = n.traits.flatMap((name) => (SPLITS[name] ?? [{ suffix: slug(name), name, level: 1 }])
    .map((p) => ({ sourceKey: `${key}.${p.suffix}`, name: p.name, level: p.level, srd: false, text: null, ...(p.part ? { covers: p.part } : {}) })));
  items.push({
    sourceKey: key, name: n.name, role: "leaf", srd: false, parentSourceKey: parentPk ? short(parentPk) : null,
    description: inheritFrom ? describe(inheritFrom, null) : null, sizes: sizeOf(inheritFrom), creatureType: "HUMANOID",
    features: [...inherited, ...own],
  });
}

// A leaf that inherits an Ability Score Increase from its parent and has its
// own keeps both texts in ONE feature: two features with the same name on
// one sheet would read as two separate increases.
for (const it of items) {
  const asi = it.features.filter((f) => f.name === "Ability Score Increase");
  if (asi.length > 1) {
    asi[0].text = asi.map((f) => f.text).filter(Boolean).join(" ") || null;
    asi[0].srd = asi.every((f) => f.srd);
    asi[0].parts = asi.map((f) => (f.srd ? "srd" : "author"));
    it.features = it.features.filter((f) => !asi.slice(1).includes(f));
  }
}

const keys = items.flatMap((i) => [i.sourceKey, ...i.features.map((f) => f.sourceKey)]);
const dupes = keys.filter((k, i) => keys.indexOf(k) !== i);
if (dupes.length) throw new Error(`duplicate source keys: ${dupes}`);
if (items.filter((i) => i.role === "parent").length !== 4 || items.filter((i) => i.role === "leaf").length !== 15)
  throw new Error(`expected 4 parents + 15 leaves, got ${items.filter((i) => i.role === "parent").length} + ${items.filter((i) => i.role === "leaf").length}`);

mkdirSync(join(here, "input"), { recursive: true });
writeFileSync(join(here, "input", "species.json"), JSON.stringify(items, null, 2) + "\n");
console.log(`${items.length} species (${items.filter((i) => i.role === "leaf").length} leaves), ${items.reduce((n, i) => n + i.features.length, 0)} features`);
