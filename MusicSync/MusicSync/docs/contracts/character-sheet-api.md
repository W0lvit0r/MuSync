# Character Sheet API (Backend)

Covers MUSYNC-97 through MUSYNC-102: the Character data model and a
five-stage D&D Beyond PDF importer, exposed through one upload endpoint.
See `docs/superpowers/specs/2026-09-12-character-sheet-backend-design.md`
for the full design (including the field-name ground truth the importers
are built against).

## 1. Import a character from a PDF

```
POST /api/{campaignId}/characters?userId={playerId}
Content-Type: multipart/form-data
Body: file (the D&D Beyond PDF export, field name "file")
```

Parses the uploaded PDF and persists a new `Character` owned by
`userId` within `campaignId`. A user can own multiple characters per
campaign — re-uploading a PDF always creates a new `Character` row; this
endpoint has no update/overwrite semantics.

- `201 Created`: the persisted `Character`, serialized as below.
- `400` if no file was attached, or if the PDF couldn't be read.
- `404` if `campaignId` doesn't exist.
- `character.manualReview: true` (with `manualReviewReason` set) means the
  spellcasting header fields' token counts disagreed and were left
  unattached rather than guessed — check the character's classes/
  spellcasting manually before trusting them. The same flag can also be
  set when a skill's governing ability can't be inferred unambiguously
  from the imported data — check `skills[]` in that case instead.

### Response body shape

A flat object mirroring the `Character` entity, with two relations
nested as arrays of their own DTOs, plus two sparse lists for Speeds and
Senses. **Most numeric fields are `{ value, modifications }` objects, not
plain numbers** — see
`docs/contracts/character-sheet-calculated-values-api.md` for the full
field list, the shared shape, and the null-value rule (a field is `null`
when it was never imported, not `{value: 0, ...}`). `savingThrowStrength`/
`savingThrowDexterity`/etc. hold the full total again (ability modifier +
proficiency bonus + Modifications) — the second meaning-change for these
six fields in this project's history:

```json
{
  "id": 1,
  "campaignId": 1,
  "ownerId": 5,
  "name": "Gordon Tumbleweed",
  "species": "Lightfoot Halfling",
  "size": "SMALL",
  "alignment": "LAWFUL_NEUTRAL",
  "strength": { "value": 15, "modifications": [] },
  "savingThrowStrength": { "value": 2, "modifications": [] },
  "savingThrowStrengthProficient": false,
  "skills": [
    { "id": 10, "skillDefinitionId": 3, "skillName": "Stealth", "mainAbility": "DEX", "governingAbility": "DEX", "modifier": { "value": -2, "modifications": [] }, "proficiency": "NONE", "disadvantage": false }
  ],
  "classes": [
    { "id": 4, "classDefinitionId": 4, "className": "Cleric", "hitDie": "D8", "level": 5, "spellcasting": [
      { "id": 1, "name": "Cleric", "spellcastingAbility": "WIS", "spellSaveDC": 16, "spellAttackBonus": 8 }
    ] }
  ],
  "maxHp": 83,
  "initiative": { "value": 4, "modifications": [] },
  "armorClass": { "value": 16, "modifications": [] },
  "defenses": [{ "defenseType": "IMMUNITY", "defendable": "FRIGHTENED" }],
  "speeds": [{ "type": "WALKING", "value": 30, "modifications": [] }],
  "senses": [{ "type": "DARKVISION", "value": 60, "modifications": [] }],
  "conditions": [],
  "strain": 0,
  "tenacity": 10,
  "manualReview": false,
  "manualReviewReason": null
}
```

`conditions`, `strain`, `tenacity`, `deathSaveSuccesses`,
`deathSaveFailures` are always present with their default values (never
imported this epic — see the design doc's scope section). `classes[].
classDefinitionId`/`className`/`hitDie` are `null` when the PDF's class
name didn't match any seeded `ClassDefinition` (e.g. a homebrew class).

See `docs/contracts/character-sheet-calculated-values-api.md` for the
full list of which fields changed shape and why, and
`docs/contracts/character-sheet-modifications-migration.md` for the FE
code changes this required.

## Open items for the FE worker to flag back if wrong

1. **No GET/list endpoint yet.** This batch (MUSYNC-97-102) only builds
   the upload endpoint. Fetching a character back for display is
   MUSYNC-103+'s job — flag if a GET is actually needed sooner.
2. **No update/re-import semantics.** Uploading a second PDF for the same
   player creates a second, independent `Character` row. Flag if
   re-importing should instead update an existing character.
