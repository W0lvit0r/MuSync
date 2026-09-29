// Builds curation/spells/input/batch-NN.json: the TEXT-ONLY view of each
// spell that both curation passes read. Open5e's structured mechanics
// (attack_roll, saving_throw_ability, damage_roll, damage_types,
// casting_options, target_count, shape_*, numeric range) are deliberately
// left out: compare.mjs uses them as an independent third opinion, so the
// passes must not see them.
//
// Usage: node make-input.mjs [batchSize=15]
import { readFileSync, writeFileSync, mkdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const batchSize = Number(process.argv[2] ?? 15);
const raw = JSON.parse(readFileSync(join(here, "source/open5e-srd-2014-spells.json"), "utf8"));
const spells = Array.isArray(raw) ? raw : Object.values(raw);

const textView = (s) => ({
  sourceKey: s.key,
  name: s.name,
  level: s.level,
  school: s.school?.name,
  castingTime: s.casting_time,
  reactionCondition: s.reaction_condition,
  range: s.range_text,
  components: { verbal: s.verbal, somatic: s.somatic, material: s.material, materialText: s.material_specified },
  duration: s.duration,
  concentration: s.concentration,
  ritual: s.ritual,
  description: s.desc,
  higherLevels: s.higher_level || null,
});

mkdirSync(join(here, "input"), { recursive: true });
let n = 0;
for (let i = 0; i < spells.length; i += batchSize) {
  n++;
  const name = `batch-${String(n).padStart(2, "0")}.json`;
  writeFileSync(join(here, "input", name), JSON.stringify(spells.slice(i, i + batchSize).map(textView), null, 2) + "\n");
}
console.log(`${spells.length} spells -> ${n} batches of <= ${batchSize}`);
