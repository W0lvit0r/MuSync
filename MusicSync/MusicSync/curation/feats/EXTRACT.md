# Feat authoring instructions (both curation passes)

You turn the 42 feats of the D&D 5e (2014) Player's Handbook into MuSync's
feat model. Another author does the same job independently. A script
compares the two feat by feat, and **the owner reviews every feat** (seeding
spec D9), so accuracy beats completeness. When the model can't express
something, or you're not sure, say so in `curationNote` and set
`unsure: true`.

## Rules you must follow

- **Independence.** Work only from your input file and this brief (plus
  `curation/species/EXTRACT.md` for the shared effect vocabulary, and the
  rulings in `curation/species/decisions.json`). Don't open any other pass
  directory, any seed file, or anything under `curation/spells/`. Don't look
  anything up on the web.
- **Never reproduce book text** (spec D8). Grappler is the only SRD feat:
  its description and parts use the given SRD text verbatim. For every
  other feat, write your own short paraphrase: the feat description is at
  most about 40 words, and each part at most about 50 words, stating the
  mechanics a player needs. Mechanics follow the 2014 Player's Handbook.
- **Never approximate** (S0 / D16). The model can't express:
  - fixed armor, weapon, tool or language proficiencies;
  - saving-throw proficiency;
  - hit-point maximum increases;
  - resistances;
  - advantage on saves by ability or against damage;
  - passive score bonuses;
  - reaction triggers, weapon-property changes, and conditional attack
    riders.
  Leave those as part text, and name what's missing in `curationNote`.
- **Ability score increases** are declared, never applied (feats D19). A
  "+1" is an `ABILITY` selection with `abilityPurpose: SCORE_INCREASE`,
  listing the abilities allowed, one pick. A fixed "+1 Constitution" is the
  same selection with just `["CON"]`.
- **S2, fixed skill proficiency:** a SKILL modification, `BONUS` +
  `PROFICIENCY_BONUS`, with a note. A chosen skill is a `PROFICIENCY`
  selection instead.

## The feat model (feats spec D4–D9)

- A feat has `repeatable` (true only when the PHB says it can be taken
  more than once), an ordered `prerequisites` list, a `description`, and
  `parts`.
- **Parts have no level** (D5). Everything is granted when the feat is
  taken.
- A part is `GRANTED`: text, plus optional uses, actions and passives.
  Or it's a **Selection** (`CHOICE`) with exactly **one** pick-count row
  at level 1 (D8).
- **Selection types** (D7):
  - `OPTIONS`: picks among `options`.
  - `ABILITY`: picks abilities. Needs `abilities`, `abilityPurpose`
    (`SCORE_INCREASE` or `SPELLCASTING`) and `allowRepeat`.
  - `SPELLS`: picks spells. Needs `spellLevel` (0 = cantrip) and an
    optional `spellClass`: a class source key (artificer, barbarian, bard,
    cleric, druid, fighter, monk, paladin, ranger, rogue, sorcerer,
    warlock, wizard) whose lists the spells must come from.
  - `PROFICIENCY`: needs `proficiencyCategory` (SKILL, LANGUAGE, TOOL,
    WEAPON or ARMOR).
  - `FEAT`: carries no extra fields.
- **Nesting** (D6), and only this shape:
  Feat → Selection (OPTIONS) → Option → Selection (any type).
  - An option may hold `selections` (nested Selections) plus its own
    uses, actions and passives.
  - A nested Selection's options can't hold Selections.
  - Example, Magic Initiate: an OPTIONS Selection "Spell List" with one
    option per class. Each option holds:
    - Cantrips: SPELLS, class, level 0, pick 2;
    - Level 1 Spell: SPELLS, class, level 1, pick 1;
    - Spellcasting Ability: ABILITY, SPELLCASTING, that class's ability,
      pick 1.
  - A filter the model can't hold (ritual spells only, spells that need
    an attack roll) goes in `curationNote`.
- **Prerequisites** (D9), all must hold. Each has a `type`:
  - `MIN_LEVEL` with `value`.
  - `MIN_ABILITY` with `value` and `abilities`: "Intelligence or Wisdom
    13 or higher" is one row, `["INT","WIS"]`, 13.
  - `SPELLCASTING`: "the ability to cast at least one spell".
  - `PROFICIENCY` with `proficiencyCategory` (ARMOR, WEAPON or TOOL) and
    `proficiencyValue`, an enum name:
    - ArmorProficiency: LIGHT_ARMOR, MEDIUM_ARMOR, HEAVY_ARMOR, SHIELDS;
    - WeaponProficiency: e.g. MARTIAL_WEAPONS;
    - ToolProficiency: e.g. THIEVES_TOOLS.
  - `FEAT` with `requiredFeat` (a feat source key).
  - `TEXT` with `text`, for anything else.

## Output shape

Write one JSON file to your output path:

```json
{ "feats": [ {
  "sourceKey": "magic-initiate",
  "repeatable": false,
  "description": "…",
  "prerequisites": [ { "type": "MIN_ABILITY", "value": 13, "abilities": ["STR"], "proficiencyCategory": null, "proficiencyValue": null, "requiredFeat": null, "text": null } ],
  "parts": [ <part>, … ],
  "curationNote": null,
  "unsure": false
} ] }
```

A **part** is:

```json
{ "sourceKey": "<feat key>.<slug>", "name": "…", "kind": "GRANTED"|"CHOICE", "description": "…",
  "uses": null, "selection": null, "options": [], "actions": [], "passives": [], "curationNote": null }
```

- `uses`, `actions` and `passives` are exactly as in
  `curation/species/EXTRACT.md`. Use-row and damage scaling-row levels are
  total character levels. `useCost > 1` needs uses. An attack action needs
  `mainAbility`, `range`, `durationAmount` and `durationUnit`.
- `selection` (CHOICE only):
  `{ "type", "proficiencyCategory", "abilities": [], "abilityPurpose", "allowRepeat": false, "spellLevel", "spellClass": null|"wizard", "picks": <int ≥ 1> }`.
  - ABILITY without `allowRepeat` can't pick more than the abilities
    listed.
  - A CHOICE has no uses, actions or passives of its own.
- `options` (OPTIONS selections only):
  `[{ "sourceKey": "<selection key>.<slug>", "name", "description", "uses", "actions", "passives", "selections": [<nested CHOICE part>] }]`.
  - Nested CHOICE parts use `"<option key>.<slug>"` keys.
  - Their options (if any) have `selections: []`.
- Source keys: lowercase, `[a-z0-9-]` plus dots, at most 64 characters,
  unique.

Then run the validator you were given until it prints OK. Your final
message is only the output path and the number of feats written.
