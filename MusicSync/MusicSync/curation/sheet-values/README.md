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
- `addPassives`: passives appended to an existing feature or option, by `sourceKey`.
  A passive may carry `proficiencies` grants `{ category, value | skill + level, firstClassOnly }`
  and/or `modifications` (same shape as the curation passes').
- `skillBonusToGrant`: converts a feature's SKILL BONUS of PROFICIENCY_BONUS modifications
  into SKILL proficiency grants (FULL) on the same passive (Keen Senses, Menacing).
- `curationNotes`: replaces a feature's `curationNote`.
- `subclassFields` (subclass file only): per-subclass scalars; today `spellcastingAbility`
  (INT for Eldritch Knight and Arcane Trickster, `null` for everyone else).

It also guarantees the keys the strict Java seed mappers require: `proficiencies` on every
passive and `spellcastingAbility` on every subclass entry.

A patch that names a key the file doesn't have fails the build -- check the key in the
seed file; never drop the patch silently.
