# sheet-values: curated patches for derived sheet values

Derived-sheet-values epic, Task 4 (amendments A7-A9). Not a curation pass of its own:
`patches.json` holds hand-curated additions that `apply-patches.mjs` applies to a seed
file's entries just before its `build-seed.mjs` writes it. All four feature builds call it:

| build | seed file |
|---|---|
| `curation/classes/build-seed.mjs` | `srd-class-features.json` |
| `curation/subclasses/build-seed.mjs` | `srd-subclasses.json` |
| `curation/species/build-seed.mjs` | `srd-species.json` |
| `curation/feats/build-seed.mjs` | `srd-feats.json` |

Because every build applies the patches, a rebuild never loses them. Never hand-edit a
generated `srd-*.json`: change `patches.json` and rebuild (`node build-seed.mjs --dry-run`,
then `node build-seed.mjs`, from the build's directory).

## What a patch can do (per seed file name)

- `addFeatures` (class file only): a whole new class feature, e.g. each class's level-1
  **Proficiencies** feature (armor/weapon/tool grants; `firstClassOnly: true` = not gained
  when multiclassing into the class).
- `addChoices` (class and species files, character creation B1/B2a): a whole new choice on a
  class or a species. `{ classKey | speciesKey, feature: { sourceKey, name, level,
  description, selection, curationNote } }` -- `classKey` in the class file, `speciesKey`
  (the species entry's `sourceKey`) in the species file. The feature is written as a
  `CHOICE`. The `selection` needs `pickCounts` and one of two types (anything else fails
  the build):
  - `type: "PROFICIENCY"` with a `proficiencyCategory`; may carry the five PROFICIENCY
    choice keys below (`fighter.skills`, `bard.instruments`, `rogue.multiclass-skill`);
  - `type: "ABILITY"` with a non-empty `abilities` list (`"STR"` ... `"CHA"`), an
    `abilityPurpose` and optionally `allowRepeat` (`half-elf.ability-score-choice`: two
    different scores other than Charisma, `SCORE_INCREASE`).
- `toChoice` (class file only): turns an existing GRANTED text feature (no uses, actions or
  passives) into a PROFICIENCY choice **in place** -- same source key, so the seeded row keeps
  its id (`rogue.expertise`, `bard.expertise`). `{ selection, curationNote? }`; name, level and
  description stay as curated.
- `selectionFields`: sets keys on an existing choice's `selection`, by `sourceKey`:
  - on a PROFICIENCY choice, the five PROFICIENCY choice keys below (the dwarves' three
    tools, Blessings of Knowledge's expertise);
  - on a SPELLS choice (character creation B3a), the five SPELLS choice keys below and
    `spellClass` (Mystic Arcanum's one use per long rest, the High Elf's wizard cantrip).

  A key of the other kind, an unknown key, or a choice of another type fails the build; so
  does `LIMITED` without `spellUses` and a rest type, or either of those without `LIMITED`.
- `addPassives`: passives appended to an existing feature or option, by `sourceKey`.
  A passive may carry `proficiencies` grants `{ category, value | skill + level, firstClassOnly }`
  and/or `modifications` (same shape as the curation passes').
- `skillBonusToGrant`: converts a feature's SKILL BONUS of PROFICIENCY_BONUS modifications
  into SKILL proficiency grants (FULL) on the same passive (Keen Senses, Menacing).
- `curationNotes`: replaces a feature's `curationNote`.
- `subclassFields` (subclass file only): per-subclass scalars; today `spellcastingAbility`
  (INT for Eldritch Knight and Arcane Trickster, `null` for everyone else).

The five PROFICIENCY choice keys of a `selection` (class, species and subclass files; the
feat file has its own Selection shape and none of them):

| key | meaning |
|---|---|
| `allowedValues` | enum constant names of the category (`ToolProficiency`, `Language`, ...); `[]` = any |
| `allowedSkills` | skill names as in `skill_definitions` (SKILL choices); `[]` = any |
| `proficiencyLevel` | `FULL` / `EXPERTISE`; `null` = FULL |
| `classScope` | class file only: `FIRST_CLASS` / `MULTICLASS` / `ANY`; `null` = ANY |
| `requiresProficiency` | an EXPERTISE choice that only offers skills the character is already proficient in |

The five SPELLS choice keys of a `selection` (all four files; the feat build emits them
itself, and sets them through `curation/feats/overrides.json`):

| key | meaning |
|---|---|
| `ritualOnly` | only ritual spells can be picked |
| `attackRollOnly` | only spells that need an attack roll can be picked |
| `spellAccess` | how the picked spells are available: `AT_WILL` / `LIMITED`; `null` = `ALWAYS` |
| `spellUses` | with `LIMITED`: uses per rest (at least 1); otherwise `null` |
| `spellRegainAt` | with `LIMITED`: `SHORT_REST` / `LONG_REST`; otherwise `null` |

`spellClass` (a global class key, or `null` = any class) sits next to `spellLevel` in all
four files.

It also guarantees the keys the strict Java seed mappers require: `proficiencies` on every
passive, `spellcastingAbility` on every subclass entry, and those ten keys (with the
defaults `[]`, `[]`, `null`, `null`, `false`, then `false`, `false`, `null`, `null`, `null`)
on every class / species / subclass selection.

Only rebuild the files whose content changes: a rebuild bumps the file's `version`, and a new
version re-applies the whole file on the next boot (for feats that resets spent spell uses).

A patch that names a key the file doesn't have fails the build -- check the key in the
seed file; never drop the patch silently.
