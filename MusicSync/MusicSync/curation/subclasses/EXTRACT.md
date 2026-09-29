# Subclass authoring instructions (both curation passes)

You turn D&D 5e (2014) subclasses into MuSync's feature-tree model: the 40
Player's Handbook subclasses plus the 4 Artificer subclasses from Tasha's
Cauldron of Everything. Another author does the same job independently. A
script compares the two, and **the owner reviews every non-SRD subclass**
(seeding spec D9), so accuracy beats completeness. Say what the model can't
hold in `curationNote`, and set `unsure: true` when you're not sure.

## Rules you must follow

- **Independence.** Work only from your input file, this brief, the shared
  vocabulary in `curation/species/EXTRACT.md` (uses, actions, damages,
  passives, modifications, conditions, spell grants) and the rulings in
  `curation/species/decisions.json`. Don't open any other pass directory,
  seed file, report, or anything under `curation/spells`,
  `curation/feats` or `curation/species` beyond those two files. Don't
  look anything up on the web.
- **SRD subclasses** (`srd: true`) come with their feature list: key,
  name, level and the verbatim `text`.
  - Output exactly those features, in that order, with `description: null`
    (the build uses the SRD text).
  - Add only the mechanics.
- **Non-SRD subclasses** (`srd: false`) come with no features. You author
  the feature list:
  - every feature the subclass grants, at the class level it's gained;
  - keys `<subclass key>.<slug>`;
  - a **paraphrased** description in your own words, at most about 60
    words, stating the mechanics a player needs. **Never reproduce book
    text** (spec D8).
- **Levels are class levels.** Every feature's `level` is at least the
  subclass's `selectionLevel` (subclasses spec D6).
- **Spell lists by tier.** Domain spells, oath spells, circle spells, a
  warlock's expanded spells and similar lists get **one feature per unlock
  level**, named like "`<List name> (3rd level)`". SRD inputs are already
  split this way: put each tier's spells on its own tier feature. Grant them
  as spell effects:
  - `ALWAYS_PREPARED` for cleric domain, paladin oath, druid circle and
    artificer specialist spells;
  - `EXPANDED_LIST` for warlock patron spells.
- **Spell names** must be the SRD spell names exactly, as listed in
  `musicsync-server/src/main/resources/seed/srd-spells.json` (you may read
  that file's `name` fields). The SRD drops proper names: "Acid Arrow", not
  "Melf's Acid Arrow"; "Black Tentacles", not "Evard's Black Tentacles". A
  spell that isn't in the SRD (for example Dissonant Whispers) is **not**
  granted: name it in `curationNote`. The validator rejects unknown names.
- **Choices at several levels** (Totem Warrior totems at 3, 6 and 14; a
  Battle Master's maneuvers growing with level; a Land druid's terrain
  spells per tier) use one `CHOICE` per level when the choice itself
  differs by level. Use one `CHOICE` with `pickCounts` rows for "you learn
  more of the same" (maneuvers: 3:3, 7:5, 10:7, 15:9).
- **Uses** that grow by level use `uses.rows` (superiority dice: FLAT 4,
  SHORT_REST, rows 7:5 and 15:6). Uses based on an ability modifier use
  `ABILITY_MODIFIER`.
- **Never approximate** (S0 / D16).
  - Leave these as text plus a note: companions and creatures (Beast
    Master's companion, the Armorer's suits, Battle Smith's Steel Defender,
    Artillerist's cannon, Wild Shape forms), damage resistances,
    proficiencies that aren't skills, conditional triggers and reactions,
    and dice that grow with level where the model has no column.
  - A skill proficiency granted outright is S2: SKILL / BONUS /
    PROFICIENCY_BONUS plus a note. A chosen one is a PROFICIENCY CHOICE.
- **Damage that scales with class level** (for example a subclass's
  cantrip-like attack) may use damage `scalingRows` (class levels 2–20).
  Otherwise write it as text.

## Feature shape

Exactly the species brief's feature shape (`kind`, `uses`, `selection`,
`options`, `actions`, `passives`, `curationNote`, `evidence`, `unsure`),
with these differences:

- Each feature also carries `name` and `level` (you author them for
  non-SRD subclasses; SRD ones copy the input).
- `description` is required for non-SRD features, and must be `null` for
  SRD ones.
- `selection.pickCounts[0].level` equals the feature's level, and rows
  increase in level and never decrease in picks.
- `selection.type` may be OPTIONS, ABILITY, SPELLS, PROFICIENCY or FEAT.
  SPELLS has no class filter on a subclass.
- Options: `[{ "sourceKey": "<feature key>.<slug>", "name", "description", "uses", "actions", "passives" }]`.
  No nested Selections on subclasses.

## Output

Write one JSON file to your output path:

```json
{ "subclasses": [ { "sourceKey": "life-domain", "features": [ … ], "curationNote": null } ] }
```

Include every subclass of your batch, in input order. Then run the
validator you were given until it prints OK. Your final message is only the
output path and the number of subclasses written.
