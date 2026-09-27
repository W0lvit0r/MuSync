# Species mechanics instructions (both curation passes)

You turn D&D 5e (2014) species traits into MuSync's feature-tree model.
Another extractor does the same job independently. A script compares the
two feature by feature, and the owner reviews every disagreement and every
non-SRD entry. **Accuracy beats completeness.** When the text doesn't
settle something, set `unsure: true` and say why in `curationNote`.

## What is already fixed (don't change it)

The input file lists every species with its features already decided:
`sourceKey`, `name`, `level` (total character level) and, for SRD traits,
the verbatim `text`. **Output exactly those features, same keys, same
order.** Don't add, drop, rename or re-level a feature. Parents have no
features; skip them.

## Independence

Work only from your input file, this brief, and the owner's rulings in
`curation/species/decisions.json`. Don't open other pass directories,
seed files, or anything under `curation/spells/`. Don't look anything up
on the web.

## Owner rulings you must apply

- **S0 (D16), never approximate.** The model can't express damage
  resistances, fixed languages, weapon/armor/tool proficiencies, extra hit
  points per level, or advantage on saves by ability or against damage
  types. Leave those as text, and name what's missing in `curationNote`.
- **Ability Score Increase is text only** (spec D20). No modifications,
  even though an ability-score target exists.
- **S2, fixed skill proficiency:** a SKILL modification with `type: BONUS`,
  `valueSource: PROFICIENCY_BONUS`, plus a note that it's a bonus, not a
  proficiency flag.
- **S3, breath-weapon damage:** an action with `attack: true` (a model
  workaround) carrying the dice and the level scaling rows. The save
  ability, DC and area go in the description and the note.
- **S4, Draconic Ancestry:** a `CHOICE` feature (`selectionType: OPTIONS`,
  one pick at level 1) with **10 options**, one per dragon. Each option
  carries uses (FLAT 1, SHORT_REST) and one Breath Weapon action with that
  dragon's damage type. Its description gives the area and save from the
  table. The separate `breath-weapon` and `damage-resistance` features stay
  plain text features.

## Non-SRD features (`srd: false`)

No book text exists in the repo, and you must never reproduce book text
from memory. **Write your own short paraphrase** as the `description`: at
most about 60 words, plain, with the mechanics a player needs. Mechanics
follow the 2014 Player's Handbook. When an Ability Score Increase feature
has `parts: ["srd", "author"]`, keep the given SRD sentence and append your
paraphrase for the authored part.

## Feature shape

For each feature output:

```json
{
  "sourceKey": "hill-dwarf.darkvision",
  "kind": "GRANTED",
  "description": null,
  "uses": null,
  "selection": null,
  "options": [],
  "actions": [],
  "passives": [],
  "curationNote": null,
  "evidence": "short quote(s) from the text that justify the mechanics",
  "unsure": false
}
```

- `kind`: `GRANTED`, or `CHOICE` when the player picks something. Never
  `OPTION` at the top level, never `SUBCLASS_SELECTION`.
- `description`: `null` for SRD features (the script uses the given
  text); your paraphrase for `srd: false` ones.
- `uses`: `null`, or
  `{ "source": "FLAT"|"ABILITY_MODIFIER"|"PER_LEVEL", "flat", "ability", "perLevelMultiplier", "rows": [{"level","maxUses"}], "regainAt": "LONG_REST"|"SHORT_REST"|"DAWN"|"NEVER" }`.
  FLAT needs `flat ≥ 1` only. A CHOICE has no uses.
- `selection` (CHOICE only, required there):
  `{ "type": "OPTIONS"|"ABILITY"|"SPELLS"|"PROFICIENCY"|"FEAT", "proficiencyCategory": "SKILL"|"LANGUAGE"|"TOOL"|"WEAPON"|"ARMOR"|null, "abilities": [..], "abilityPurpose": "SCORE_INCREASE"|"SPELLCASTING"|null, "allowRepeat": false, "spellLevel": null, "pickCounts": [{"level","picks"}] }`.
  - The first `pickCounts` row's level equals the feature's level.
  - PROFICIENCY needs a category.
  - ABILITY needs abilities and a purpose, and picks can't exceed the
    number of abilities.
  - SPELLS needs `spellLevel` (0 = cantrip). It can't be restricted to a
    class list on a species, so note the restriction.
  - A choice the model can't narrow (for example "smith's tools, brewer's
    supplies, or mason's tools") is still declared with its category, with
    the allowed list in the note.
- `options` (OPTIONS choices only):
  `[{ "sourceKey": "<feature key>.<slug>", "name", "description", "uses", "actions", "passives" }]`.
  Options have no level of their own.
- `actions`: `[{ "name", "description", "actionType": "ACTION"|"BONUS_ACTION"|"REACTION"|"FREE_ACTION", "attack": bool, "mainAbility", "range", "durationAmount", "durationUnit": "SECONDS"|"MINUTES"|"HOURS"|"DAYS"|"ROUNDS", "useCost": 1, "damages": [...] }]`.
  - Only a feature (or option) with `uses` can have an action with
    `useCost > 1`.
  - `attack: true` requires `mainAbility`, `range ≥ 0`, `durationAmount ≥ 1`
    and `durationUnit`, and allows at most 2 damages.
  - `attack: false` has no damages and none of those fields.
- `damages`: `[{ "die": "D4".."D20"|"NONE", "amount", "baseDamage", "damageType", "valueSource": "FLAT", "abilityRef": null, "castQuantity": 1, "scalingRows": [{"level","amount","die","flatDamage"}] }]`.
  - Scaling rows use **total character level** 2–20, carry forward, and
    null means unchanged.
- `passives`: `[{ "name", "description", "modifications": [...], "conditions": [...], "spells": [...] }]`.
  - Modification:
    `{ "targetType": "ADJUSTABLE_VALUE"|"SKILL"|"SAVING_THROW"|"SPEED"|"SENSE", "adjustableValue"|"skill"|"savingThrowAbility"|"speedType"|"senseType": <one, matching targetType>, "type": "BONUS"|"SET_BASE"|"OVERRIDE", "valueSource": "FLAT"|"ABILITY_MODIFIER"|"PROFICIENCY_BONUS"|"LEVEL", "flatValue", "sourceAbility", "label" }`.
    - `skill` is the skill's English name ("Perception").
    - `speedType`: WALKING, SWIMMING, CLIMBING, FLYING, BURROWING.
    - `senseType`: DARKVISION, BLINDSIGHT, TREMORSENSE, TRUESIGHT.
    - Darkvision 60 ft is SENSE / DARKVISION / SET_BASE / FLAT 60.
    - A base walking speed of 25 ft is SPEED / WALKING / SET_BASE / FLAT 25.
    - FLAT needs `flatValue`; ABILITY_MODIFIER needs `sourceAbility`.
  - Condition: `{ "condition": <BLINDED, CHARMED, DEAFENED, EXHAUSTION, FRIGHTENED, GRAPPLED, INCAPACITATED, INVISIBLE, PARALYZED, PETRIFIED, POISONED, PRONE, RESTRAINED, STUNNED, UNCONSCIOUS>, "mode": "APPLY"|"IMMUNE"|"ADVANTAGE_AGAINST" }`.
    - "Advantage on saving throws against being charmed" is CHARMED /
      ADVANTAGE_AGAINST.
    - Advantage against the poisoned *condition* is POISONED /
      ADVANTAGE_AGAINST. Advantage on saves against poison *in general*,
      and resistance to poison damage, are text (S0).
  - Spell: `{ "spellName": "Thaumaturgy", "accessType": "PERMANENT"|"LIMITED", "maxUses": null|1, "regainAt": null|"LONG_REST" }`.
    - LIMITED needs `maxUses` and `regainAt`; PERMANENT has neither.
    - A cantrip is PERMANENT.
    - A spell "once per long rest" is LIMITED, 1, LONG_REST.
    - A spell that unlocks at a later level lives on the feature at that
      level; the split is already done in the input.

## Species-level fields

Per leaf also output `spellcastingAbilities`: the abilities its species
spells use ("Charisma is your spellcasting ability for these spells" →
`["CHA"]`), or `[]`.

## Output

Write one JSON file to your output path:

```json
{ "species": [ { "sourceKey": "hill-dwarf", "spellcastingAbilities": [], "features": [ … ] } ] }
```

Include every leaf in input order, and every feature of that leaf in input
order. Then run the validator you were given until it prints OK. Your
final message is only the output path and the number of species written.
