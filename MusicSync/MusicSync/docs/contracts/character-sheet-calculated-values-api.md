# Character Sheet API — Calculated Values

Follow-up to `docs/contracts/character-sheet-api.md` and
`docs/contracts/character-sheet-modifications-migration.md`. As of this
story, `GET`/`POST /{campaignId}/characters` return *calculated* values
(MUSYNC-134's Modifications applied) instead of raw stored numbers, for
every field covered by that epic. Nothing else on the response changed —
see the other two docs for the rest of the shape.

## The shared shape

```json
{ "value": 18, "modifications": [] }
```

`modifications` is a list of every applied Modification:
```json
{ "type": "BONUS", "origin": "PASSIVE", "value": 2, "label": "Bull's Strength" }
```
`type` is `"BONUS" | "SET_BASE" | "OVERRIDE"`, `origin` is `"PASSIVE" |
"MANUAL"`. **This list is empty on every response today** — no Modification
producer (Passives, manual edits) exists yet. The shape is real and
final; the data behind it isn't yet.

`modifications` is always a list — `[]`, never `null` — even when the
wrapper itself is present with a `value`.

## Fields using this shape

On `CharacterDTO`, these fields **changed type** from a plain number to
the shape above — same field name, same position in the payload:

- `strength`, `dexterity`, `constitution`, `intelligence`, `wisdom`, `charisma`
- `armorClass`, `initiative`
- `savingThrowStrength`, `savingThrowDexterity`, `savingThrowConstitution`,
  `savingThrowIntelligence`, `savingThrowWisdom`, `savingThrowCharisma`
  (this is the *second* meaning-change for these six fields this epic —
  they now hold the full total again, ability modifier + proficiency
  bonus + Modifications, same as before MUSYNC-142 ever touched them)

**Any of the above can be `null`** — meaning the underlying value was
never imported for this character (exactly what `null` already meant
before this change; it's just carried through the new shape now instead
of being a bare `null` number).

On `CharacterSkillDTO`:
- `modifier` (new, `{value, modifications} | null` — `null` iff the
  character's score for this skill's `governingAbility` was never
  imported)
- `governingAbility` (new, plain string — `"STR" | "DEX" | "CON" | "INT" |
  "WIS" | "CHA"`, never `null`)

`governingAbility` is not a replacement for the existing `mainAbility`
field — both stay on the response. `mainAbility` is the shared
`SkillDefinition`'s rulebook-default ability for that skill (same value
for every character who has it). `governingAbility` is per-character,
seeded from `mainAbility` at import but independently changeable, and is
the one `modifier`'s calculation actually reads.

## New lists on `CharacterDTO`

```json
"speeds": [
  { "type": "WALKING", "value": 30, "modifications": [] }
],
"senses": [
  { "type": "DARKVISION", "value": 60, "modifications": [] }
]
```
`type` for `speeds[]` is `"WALKING" | "SWIMMING" | "CLIMBING" | "FLYING" |
"BURROWING"`; for `senses[]` it's `"DARKVISION" | "BLINDSIGHT" |
"TREMORSENSE" | "TRUESIGHT"`. Both lists are **sparse** — a type only
appears at all if the character actually has it (never a zero-value
entry for an absent one), so `[]` is a normal, common response, not an
error state. No `null` case for an individual entry's `value` — if an
entry is in the list, it always has a real number.

## What this resolves from the migration doc

`docs/contracts/character-sheet-modifications-migration.md` flagged
`skills[].modifier` and the five speed fields as having "no correct
value to show yet." That's resolved now — `modifier` is back (calculated,
not persisted) and `speeds[]`/`senses[]` replace the old flat fields
entirely. See that doc for the FE code changes those still need
(`SkillPanels.tsx`, `DefensesMovement.tsx`/`defensesMovementUtils.ts`) —
this story only changed what the backend sends, not the FE code
consuming it.
