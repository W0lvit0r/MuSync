# Class feature authoring instructions (both curation passes)

You turn the class features of the 13 D&D 5e (2014) classes into MuSync's
feature-tree model: the 12 Player's Handbook classes plus the Artificer from
Tasha's Cauldron of Everything. Another author does the same job
independently. A script compares the two, and **the owner reviews every
disagreement and every Artificer feature** (seeding spec D9), so accuracy
beats completeness. Say what the model can't hold in `curationNote`, and set
`unsure: true` when you're not sure.

## Rules you must follow

- **Independence.** Work only from your input file, this brief, the shared
  vocabulary in `curation/species/EXTRACT.md` (uses, actions, damages,
  passives, modifications, conditions, spell grants), the Selection and
  nesting rules in `curation/feats/EXTRACT.md` ("The feat model" section),
  and the rulings in `curation/species/decisions.json`. Don't open any other
  pass directory, seed file, report, or anything else under `curation/`.
  Don't look anything up on the web.
- **Not yours** (other seeders own them, seeding spec D14): hit dice,
  saving throws, armor/weapon/tool/skill proficiencies of the class,
  equipment, hit points, the Subclass Selection feature (Primal Path, Divine
  Domain, …), spell slots, cantrips/spells known and caster progression. The
  **Ability Score Improvement** features are also not yours: the build
  writes them for every class from `asiLevels`. Don't author any of these.
- **Spellcasting and Pact Magic** stay text only: no uses, actions,
  passives or selections. Casting itself is modelled elsewhere.
- **SRD classes** (`srd: true`) come with their feature list: key, name,
  level, every level the feature improves at (`levels`) and the verbatim
  `text`.
  - Output exactly those features, in that order, with `description: null`
    (the build uses the SRD text).
  - Add only the mechanics.
  - `table` holds class-table columns by class level (Rages, Ki Points,
    Sorcery Points, Invocations Known, Sneak Attack dice). Use them for use
    rows, pick-count rows and damage scaling rows. A column like "Rage
    Damage" or "Martial Arts" die with nowhere to go stays text plus a note.
  - `optionsText` (Eldritch Invocations only) is the option catalogue: make
    one option per invocation, with its prerequisite in the option's
    description (the model has no option prerequisites; say so in the
    feature's `curationNote`).
- **The Artificer** (`srd: false`) comes with no features. You author the
  full list: every Artificer class feature at the level it's gained (not
  Ability Score Improvement, not Artificer Specialist, not Spellcasting's
  slot table — but do include a text-only "Spellcasting" feature at level 1).
  - Keys `artificer.<slug>`.
  - A **paraphrased** description in your own words, at most about 60 words,
    stating the mechanics a player needs. **Never reproduce book text**
    (spec D8). Options (infusions) at most about 40 words each.
  - Artificer Infusions are one `CHOICE` (OPTIONS) with `pickCounts` for
    infusions known (2:4, 6:6, 10:8, 14:10, 18:12), one option per infusion
    from Tasha's Cauldron. Infusions that require a minimum artificer level
    say so in the option's description.
- **Levels are class levels.** A feature's `level` is its input level; for
  the Artificer, the level the feature is gained.

## Mechanics guidance

- **Uses that grow by level** use `uses.rows` at class levels (Rage: FLAT 2,
  LONG_REST, rows from the Rages column; Action Surge: FLAT 1, SHORT_REST,
  row 17:2). Pools equal to your class level times something are
  `PER_LEVEL` with `perLevelMultiplier` (Ki: 1; Lay on Hands: 5; Sorcery
  Points: 1). Uses based on an ability modifier are `ABILITY_MODIFIER`.
  Something the model can't express (unlimited rages at 20, "1 + your
  Charisma modifier", a regain that improves from long to short rest at a
  later level) is modelled as far as it goes, with the rest in the note.
- **Channel Divinity (cleric)** is a pool: FLAT 1, SHORT_REST, rows 6:2 and
  18:3, holding the Turn Undead action (useCost 1). Subclass Channel
  Divinity options live in the subclasses and aren't yours. Destroy Undead's
  CR threshold rows are text.
- **Actions that spend another feature's pool** (Stunning Strike and Flurry
  of Blows spend ki; Metamagic spends sorcery points) can't point at that
  pool. Put the action on the feature that owns the pool when the SRD text
  describes it there (Ki lists Flurry of Blows, Patient Defense and Step of
  the Wind), with `useCost` = its cost. Otherwise leave text plus a note.
- **Option lists** (Fighting Style, Eldritch Invocations, Pact Boon,
  Metamagic, Favored Enemy types, Natural Explorer terrains) are one
  `CHOICE` of type OPTIONS with `pickCounts` rows for "you gain more of the
  same" (Invocations from the Invocations Known column; Metamagic 3:2, 10:3,
  17:4). SRD option text is short: write each option's `description` as a
  close summary of the SRD text (SRD text may be reused).
- **Nested Selections** (feats D6) are allowed in class options: an option
  may hold `selections`, each a CHOICE part with `picks` (Pact of the Tome:
  SPELLS, level 0, pick 3, no class filter; its "any class" filter is the
  default). Top-level CHOICE features use `pickCounts`, not `picks`.
- **SPELLS selections** need `spellLevel` (0 = cantrip) and may set
  `spellClass` (a class key). Mystic Arcanum (one feature per level) is
  SPELLS, warlock, its spell level, 1 pick. A pick whose level the model
  can't fix (Magical Secrets: any level you can cast) stays text plus a
  note.
- **Expertise** (doubling a proficiency bonus) can't be expressed: text
  plus a note. Not a PROFICIENCY selection.
- **Never approximate** (S0 / D16). Leave as text plus a note: damage
  resistances and immunities to damage types, conditional triggers and
  reactions, riders on attacks (Sneak Attack, Divine Smite, Brutal
  Critical), wild shape forms, companions, extra attacks, advantage on
  saving throws, speed or AC changes gated on armor you wear **unless** the
  gate is the feature's whole point (Unarmored Defense is modelled: AC
  SET_BASE 10 + the two ability modifiers, as two BONUS ABILITY_MODIFIER
  rows; note the "no armor" gate).
- A skill proficiency granted outright is S2: SKILL / BONUS /
  PROFICIENCY_BONUS plus a note. A chosen one is a PROFICIENCY CHOICE.
- **Spell names** must be SRD spell names exactly, as listed in
  `musicsync-server/src/main/resources/seed/srd-spells.json` (you may read
  that file's `name` fields). A non-SRD spell is named in `curationNote`,
  not granted. The validator rejects unknown names. Spells cast at will via
  an invocation are `PERMANENT` spell grants.
- **Damage that scales with class level** (Sneak Attack as a rider is text;
  an attack action you model) may use damage `scalingRows` at class levels.

## Feature shape

Exactly the subclass brief's feature shape:

```json
{ "sourceKey": "<class key>.<slug>", "name": "…", "level": 1, "kind": "GRANTED"|"CHOICE",
  "description": null, "uses": null, "selection": null, "options": [], "actions": [], "passives": [],
  "curationNote": null, "evidence": "…", "unsure": false }
```

- `description` is required for Artificer features, and must be `null` for
  SRD ones.
- `selection` (CHOICE only):
  `{ "type", "proficiencyCategory", "abilities": [], "abilityPurpose", "allowRepeat": false, "spellLevel", "spellClass": null, "pickCounts": [{ "level", "picks" }] }`.
  `pickCounts[0].level` equals the feature's level; rows increase in level
  and never decrease in picks.
- Options: `{ "sourceKey": "<feature key>.<slug>", "name", "description", "uses", "actions", "passives", "selections": [] }`.
  A nested selection is `{ "sourceKey": "<option key>.<slug>", "name", "kind": "CHOICE", "description", "selection": { …, "picks": <int> }, "options": [] }`
  (its options, if any, have `selections: []`).
- Source keys: lowercase `[a-z0-9-]` plus dots, at most 64 characters,
  unique. Shorten long option slugs.
- Use-row and scaling-row levels are class levels.

## Output

Write one JSON file to your output path:

```json
{ "classes": [ { "classKey": "barbarian", "features": [ … ], "curationNote": null } ] }
```

Include every class of your batch, in input order. Then run the validator
you were given until it prints OK. Your final message is only the output
path and the number of features written.
