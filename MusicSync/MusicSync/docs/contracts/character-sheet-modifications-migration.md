# Character Sheet API — Breaking Changes from MUSYNC-134 (Data Model - Modifications)

MUSYNC-134 changed the persisted data model behind Ability Scores, Armor
Class, Initiative, Speeds, Senses, Saving Throws, and Skills, in
preparation for a future epic that will let Passives and manual edits
adjust those values. It did **not** add any new endpoint or expose a
calculated value anywhere — this batch is backend data-model only. See
`docs/contracts/character-sheet-api.md` for the full current API surface;
this doc only covers what changed and what breaks.

**Backend status:** merged to `master`, not yet deployed.
**Action needed:** three `CharacterDTO`/`CharacterSkillDTO` fields were
removed. Checked directly against this repo's current source — all three
are actively read by the FE today, so this will break on deploy without
a change on that side.

## What broke, file by file

### 1. `skills[].modifier` is gone

**`src/pages/CharacterSheet/SkillPanels.tsx:54`**
```tsx
<span>{formatModifier(skill.modifier)}</span>
```
`skill.modifier` will be `undefined` the moment this deploys. Every
skill row's displayed number goes blank/`NaN`.

**Why:** a Skill's modifier is no longer persisted at all — it's always
calculated on demand now (governing ability's modifier + a
proficiency-scaled bonus + any Modifications), never stored as a flat
number. There's a real calculator for this on the backend
(`SkillCalculator`), but nothing exposes its result over the API yet.

**What to do:** there is currently no correct value to show here. Either
hide the modifier for now (show proficiency only, via the existing
`ProficiencyHexagon`) until a calculated-value endpoint exists, or treat
this as the trigger to request that endpoint — see "What's next" below.

### 2. `walkingSpeed`/`climbingSpeed`/`swimmingSpeed`/`flyingSpeed`/`burrowingSpeed` are gone

**`src/pages/CharacterSheet/defensesMovementUtils.ts:10-16`**
```ts
export interface MovementSpeeds {
  walkingSpeed: number;
  climbingSpeed: number;
  swimmingSpeed: number;
  flyingSpeed: number;
  burrowingSpeed: number;
}
```
**`src/pages/CharacterSheet/DefensesMovement.tsx:19`**
```tsx
const movementEntries = buildMovementEntries(character);
```
`buildMovementEntries` reads all five fields off `character` — all
`undefined` after this deploys, so `entries.filter((e) => e.speed !== 0)`
keeps every one of them (`undefined !== 0`) and renders `undefined ft.`
for all five, instead of the intended "only show non-zero speeds."

**Why:** Speeds moved from five always-present columns on `Character` to
a sparse list — one entry per speed type the character actually has,
each with its own base value (Modifications will stack on top of it
later). Same change for Senses (below), including a sense the old model
never had at all: `BLINDSIGHT`.

**What to do:** this needs a real endpoint change on the backend before
the FE can be fixed properly — see "What's next."

### 3. `darkvision`/`truesight`/`tremorsense` are gone

Declared in `src/types/CharacterSheetTypes.ts:246-248` but — checked —
nothing in this FE codebase currently reads or renders them. No visible
breakage today, but the type fields are stale and should come out
alongside the speed fields whenever this is fixed for real (see below).
Note `BLINDSIGHT` is a new sense type the backend now tracks that the
old model never had at all.

### 4. `savingThrowModifiers` is gone

Declared in `src/types/CharacterSheetTypes.ts:227` (`string | null`) but
— checked — nothing in this FE codebase reads it either. It was always
an unused raw-text field on the backend too (a leftover from the
original PDF-import story, never wired to anything). Safe to delete the
type field with zero functional impact.

### 5. `savingThrowStrength`/`savingThrowDexterity`/etc. — same field, different number

These fields are **not removed**, but as of this epic they mean
something different: they used to be the flat total (ability modifier +
proficiency bonus already added in), now they're the raw ability
modifier only. `proficiencyBonus` is still on the response (unchanged)
— add it yourself when `savingThrow<Ability>Proficient` is true if you
want the old displayed number:
```
displayed = savingThrow<Ability> + (savingThrow<Ability>Proficient ? proficiencyBonus : 0)
```
**Checked — this needs a code change.**
`src/pages/CharacterSheet/AbilitiesSavingThrows.tsx:19-26,41` passes
`character.savingThrowStrength` (etc.) straight into
`formatModifier(savingThrow)` with no proficiency-bonus addition
anywhere in that file. **This is the one item in this list that fails
silently** — every proficient saving throw will display a number that's
low by exactly `proficiencyBonus`, with no crash and no blank field to
notice. Fix: apply the formula above before calling `formatModifier` for
each of the six abilities, using the matching
`savingThrow<Ability>Proficient` flag already on `CharacterDTO`
(unchanged by this epic).

### 6. `manualReview`/`manualReviewReason` — same fields, one more trigger

No type change, but `manualReview` can now also be set when a Skill's
governing ability couldn't be inferred unambiguously from the imported
PDF data (previously it only fired on a spellcasting-header mismatch).
If the FE has any UI copy explaining what `manualReview: true` means to
a user, it's no longer exclusively about spellcasting.

## Minimum fix to stop the bleeding (no backend change needed)

1. `SkillPanels.tsx`: drop the `formatModifier(skill.modifier)` span, or
   swap it for something that doesn't assume a persisted number.
2. `DefensesMovement.tsx` / `defensesMovementUtils.ts`: `buildMovementEntries`
   needs to stop assuming the five fields exist — cheapest immediate fix
   is to render "None" unconditionally (matching the empty-state branch
   already in `DefensesMovement.tsx`) until the sparse-list shape is
   available from the API.
3. Delete `walkingSpeed`/`climbingSpeed`/`swimmingSpeed`/`flyingSpeed`/
   `burrowingSpeed`/`darkvision`/`truesight`/`tremorsense`/
   `savingThrowModifiers`/`skills[].modifier` from `CharacterSheetTypes.ts`
   so TypeScript catches the two call sites above instead of silently
   typing them as `number`/`string | null` forever.
4. Fix `AbilitiesSavingThrows.tsx` per item 5 above — this one's a
   silent wrong-number bug, not a compile error, so TypeScript won't
   catch it for you.

## What's next (not this epic, flagging for planning)

None of Speeds, Senses, or Skill modifiers have a correct value to
display at all right now — the backend can *calculate* them
(`CharacterValueCalculator`, `SpeedSenseCalculator`, `SavingThrowCalculator`,
`SkillCalculator` all exist and are tested), but nothing returns the
result over HTTP yet. The natural follow-up story is a calculated-values
addition to the character response — likely `speeds[]`/`senses[]` arrays
shaped like `{ type, value }` and a `calculatedModifier` (or similar) on
each skill — so the FE gets real numbers instead of working around a gap.
Flag this back if you want it scoped now rather than after deploy.

## Update: calculated values are now available

The "What's next" section above is done — see
`docs/contracts/character-sheet-calculated-values-api.md` for the real
shape. `skills[].modifier` and `speeds[]`/`senses[]` now carry real
calculated numbers (still always an empty `modifications` list today,
since no Modification producer exists yet, but the values themselves
are correct). The FE code changes this doc originally described are
still needed — only the "there's no correct value to show yet" framing
is now out of date.
