// Builds curation/feats/input/feats.json: the fixed list of the 42 feats of
// the 2014 Player's Handbook (umbrella seeding spec inventory), with keys and
// names fixed here so both passes cover exactly the same feats.
//
// Grappler is the only SRD feat: its text comes verbatim from the pinned
// Open5e snapshot. The other 41 have no text in the repo (spec D8): the
// passes author paraphrased descriptions and full mechanics, and every one
// of them goes to the owner for review (spec D9).
//
// Usage: node make-input.mjs
import { readFileSync, writeFileSync, mkdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const read = (f) => JSON.parse(readFileSync(join(here, "source", f), "utf8"));
const srdFeats = new Map(read("open5e-srd-2014-Feat.json").map((f) => [f.fields.name, { key: f.pk, ...f.fields }]));
const benefits = read("open5e-srd-2014-FeatBenefit.json");

const PHB_FEATS = [
  "Actor", "Alert", "Athlete", "Charger", "Crossbow Expert", "Defensive Duelist", "Dual Wielder", "Dungeon Delver",
  "Durable", "Elemental Adept", "Grappler", "Great Weapon Master", "Healer", "Heavily Armored", "Heavy Armor Master",
  "Inspiring Leader", "Keen Mind", "Lightly Armored", "Linguist", "Lucky", "Mage Slayer", "Magic Initiate",
  "Martial Adept", "Medium Armor Master", "Mobile", "Moderately Armored", "Mounted Combatant", "Observant",
  "Polearm Master", "Resilient", "Ritual Caster", "Savage Attacker", "Sentinel", "Sharpshooter", "Shield Master",
  "Skilled", "Skulker", "Spell Sniper", "Tavern Brawler", "Tough", "War Caster", "Weapon Master",
];
if (PHB_FEATS.length !== 42 || new Set(PHB_FEATS).size !== 42) throw new Error("expected 42 distinct feats");

const slug = (s) => s.toLowerCase().replace(/['’]/g, "").replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "");
const feats = PHB_FEATS.map((name) => {
  const srd = srdFeats.get(name);
  return {
    sourceKey: slug(name),
    name,
    srd: !!srd,
    text: srd
      ? {
          description: srd.desc,
          prerequisite: srd.prerequisite || null,
          benefits: benefits.filter((b) => b.fields.parent === srd.key).map((b) => b.fields.desc),
        }
      : null,
  };
});
if (feats.filter((f) => f.srd).length !== 1) throw new Error("expected exactly one SRD feat (Grappler)");

mkdirSync(join(here, "input"), { recursive: true });
writeFileSync(join(here, "input", "feats.json"), JSON.stringify(feats, null, 2) + "\n");
console.log(`${feats.length} feats (${feats.filter((f) => f.srd).length} SRD)`);
