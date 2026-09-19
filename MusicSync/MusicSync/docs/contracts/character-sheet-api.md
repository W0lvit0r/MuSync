# Character Sheet API (Backend)

Covers MUSYNC-97 through MUSYNC-102 (the Character data model and a
five-stage D&D Beyond PDF importer, exposed through the upload endpoint
below) plus the read model from MUSYNC-103's AC that MUSYNC-104-106's
display stories consume. See
`docs/superpowers/specs/2026-09-12-character-sheet-backend-design.md`
for the full import design (including the field-name ground truth the
importers are built against).

## 1. List a player's characters in a campaign

```
GET /api/{campaignId}/characters?userId={playerId}
```

`200 OK`, **always** — an empty array if this player has no characters in
this campaign yet, never a 404 for that case. Each entry is the same
`CharacterDTO` shape as the import response below:

```json
[
  { "id": 1, "campaignId": 1, "ownerId": 5, "name": "Gordon Tumbleweed", "..." : "..." }
]
```

`404` only if `campaignId` itself doesn't exist.

A player can own multiple characters per campaign (see the import
endpoint's note below) — this returns all of them, not just one. For the
common case of exactly one character, use `[0]`. If a player has more
than one, MUSYNC-103's Dashboard-entry flow doesn't yet specify how to
pick between them — flag it back if that's needed now rather than later.

## 2. Import a character from a PDF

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
  set when a skill's governing ability can't be inferred unambiguously —
  check `skills[]` in that case instead.

### Response body shape

A flat object mirroring the `Character` entity field-for-field (see
`CharacterDTO` — every scalar field below has an entry there; nothing is
omitted), with two relations nested as arrays of their own DTOs, plus two
sparse lists for Speeds and Senses. **Most numeric fields are
`{ value, modifications }` objects, not plain numbers** — see
`docs/contracts/character-sheet-calculated-values-api.md` for the full
field list, the shared shape, and the null-value rule (a field is `null`
when it was never imported, not `{value: 0, ...}`). The example below is
abbreviated for space in a couple of spots, marked `// ...`; where a
field repeats per-ability (abilities, saving throws,
saving-throw-proficiency flags) **all six** — `strength`/`dexterity`/
`constitution`/`intelligence`/`wisdom`/`charisma`, same suffix pattern
for `savingThrow*`/`savingThrow*Proficient` — are present on the real
response, not just the one shown here. `savingThrowStrength`/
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
  "background": "Sailor",
  "gender": "Female",
  "age": "34",
  "size": "SMALL",
  "height": "2'10\"",
  "weight": "35 lb.",
  "alignment": "LAWFUL_NEUTRAL",
  "faith": "Yondalla",
  "skin": "Tan",
  "eyes": "Hazel",
  "hair": "Black",

  "strength": { "value": 15, "modifications": [] },
  "dexterity": { "value": 18, "modifications": [] },
  "constitution": { "value": 14, "modifications": [] },
  "intelligence": { "value": 10, "modifications": [] },
  "wisdom": { "value": 12, "modifications": [] },
  "charisma": { "value": 8, "modifications": [] },

  "savingThrowStrength": { "value": 2, "modifications": [] },
  "savingThrowDexterity": { "value": 7, "modifications": [] },
  "savingThrowConstitution": { "value": 2, "modifications": [] },
  "savingThrowIntelligence": { "value": 0, "modifications": [] },
  "savingThrowWisdom": { "value": 1, "modifications": [] },
  "savingThrowCharisma": { "value": -1, "modifications": [] },
  "savingThrowStrengthProficient": false,
  "savingThrowDexterityProficient": true,
  "savingThrowConstitutionProficient": false,
  "savingThrowIntelligenceProficient": false,
  "savingThrowWisdomProficient": false,
  "savingThrowCharismaProficient": false,
  "proficiencyBonus": 3,

  "skills": [
    { "id": 10, "skillDefinitionId": 3, "skillName": "Stealth", "mainAbility": "DEX", "governingAbility": "DEX", "modifier": { "value": -2, "modifications": [] }, "views": ["COMBAT", "EXPLORATION"], "proficiency": "NONE", "disadvantage": false }
  ],
  "classes": [
    { "id": 4, "classDefinitionId": 4, "className": "Cleric", "hitDie": "D8", "level": 5, "spellcasting": [
      { "id": 1, "name": "Cleric", "spellcastingAbility": "WIS", "spellSaveDC": 16, "spellAttackBonus": 8 }
    ] }
  ],

  "maxHp": 83,
  "currentHp": 83,
  "tempHp": 0,
  "initiative": { "value": 4, "modifications": [] },
  "armorClass": { "value": 16, "modifications": [] },
  "defenses": [{ "defenseType": "IMMUNITY", "defendable": "FRIGHTENED" }],
  "speeds": [{ "type": "WALKING", "value": 30, "modifications": [] }],
  "senses": [{ "type": "DARKVISION", "value": 60, "modifications": [] }],

  "passivePerception": 13,
  "passiveInsight": 11,
  "passiveInvestigation": 10,

  "heroicInspiration": false,
  "deathSaveSuccesses": 0,
  "deathSaveFailures": 0,
  "conditions": [],
  "strain": 0,
  "tenacity": 10,

  "armorProficiencies": ["LIGHT_ARMOR", "MEDIUM_ARMOR"],
  "weaponProficiencies": ["SIMPLE_WEAPONS", "MARTIAL_WEAPONS"],
  "toolProficiencies": ["THIEVES_TOOLS"],
  "languages": ["COMMON", "ELVISH"],

  "copper": 0,
  "silver": 0,
  "gold": 120,
  "electrum": 0,
  "platinum": 0,
  "carriedWeight": 45,
  "encumberedWeight": 150,
  "pushWeight": 300,
  "items": "// ... free-text inventory list",
  "attunedItems": "// ... free-text attuned-items list",

  "manualReview": false,
  "manualReviewReason": null
}
```

`conditions`, `strain`, `tenacity`, `deathSaveSuccesses`,
`deathSaveFailures` are always present with their default values (never
imported this epic — see the design doc's scope section). `classes[].
classDefinitionId`/`hitDie` are `null` when the PDF's class name didn't
match any seeded `ClassDefinition` (e.g. a homebrew class) — those two
genuinely require a definition. `classes[].className` falls back to the
class name exactly as parsed from the PDF (BE-3), so a homebrew class
still has something to display — but only for characters imported from
BE-3 onward. `V17` backfilled `name` as `NULL` for every pre-existing
`character_classes` row (the value was never stored before BE-3, so
there is nothing to recover), so a homebrew class entry imported before
this feature shipped still returns `className: null`. Callers must
null-check `className` rather than assume the fallback always fires.
When a `ClassDefinition` does match, `className` is always the
definition's name (the canonical spelling), even if it differs from
what the PDF's own text said.

`skills[].views` is the `SkillDefinition`'s `CharacterSheetView` set —
`"COMBAT"`/`"EXPLORATION"`/`"SOCIAL"`, zero or more. This is what
MUSYNC-106's three panels filter on: a skill belongs in the Combat panel
iff `views` contains `"COMBAT"`, and so on — a skill can appear in more
than one panel. A custom (non-standard) skill imported from the PDF
always has `views: []` (MUSYNC-100 never sets it), so it won't appear in
any panel today, but the field is there once `views` gets set some other
way.

`skills[].mainAbility` and `skills[].governingAbility` are two different
fields, not a rename — both are present and neither is going away.
`mainAbility` comes from the shared `SkillDefinition` row (e.g. Stealth
is always DEX for every character — the rulebook default). `governingAbility`
is per-character, seeded from `mainAbility` at import but changeable
afterward (a feat or class feature can let one character use a
different ability for a skill than the book default), and it's what
`modifier`'s calculation actually uses — see
`docs/contracts/character-sheet-calculated-values-api.md`.

### ⚠️ Breaking change (MUSYNC-118/119/120): proficiencies are now typed sets, not strings

`armorProficiencies`, `weaponProficiencies`, `toolProficiencies`, and
`languages` used to be comma-joined free text straight out of the PDF
(e.g. `"Light Armor, Medium Armor"`). They're now arrays of enum
constants — `ArmorProficiency`, `WeaponProficiency`, `ToolProficiency`,
`Language` respectively (see the values list in MUSYNC-118's epic
description, or the enum source under
`musicsync-common/src/main/java/org/wolvitor/enums/`). If the FE already
built against the old string shape for these four fields, it needs to
switch to consuming an array of these constants instead — nothing else on
the response changed.

**Turning a constant into something a player can read (MUSYNC-250).** The
character payload carries the constant only (`HEAVY_ARMOR`,
`CROSSBOW_LIGHT`), never a display string. `GET /api/proficiencies/labels`
serves the enum → PHB display-name mapping for all four enums at once:

```json
{
  "armorProficiencies": { "HEAVY_ARMOR": "Heavy Armor", "...": "..." },
  "weaponProficiencies": { "CROSSBOW_LIGHT": "Crossbow, Light", "...": "..." },
  "toolProficiencies": { "ALCHEMISTS_SUPPLIES": "Alchemist's Supplies", "...": "..." },
  "languages": { "THIEVES_CANT": "Thieves' Cant", "...": "..." }
}
```

Static reference data — not campaign- or character-scoped, nothing
persisted, safe to fetch once and cache for the session. Every constant of
each enum is always present, derived from `values()` at call time, so a
constant added to an enum appears here without a code change. Don't
reconstruct these names on the client by prettifying the constant: three
weapon names contain an internal comma and many tool names an apostrophe,
neither of which survives a naive `HEAVY_ARMOR` → `Heavy Armor` transform.

Two known parsing caveats worth knowing about:

1. **A real proficiency can silently disappear.** The four enums are a
   fixed list; a real character's PDF can contain a tool/weapon/language
   that isn't in that list. `ToolProficiency.HERBALISM_KIT` was added
   after a real sample turned this up, but three other standard PHB
   "other" tools — Disguise Kit, Forgery Kit, Poisoner's Kit — are still
   missing the same way (not added speculatively without a confirmed
   real-world hit). Any such entry is dropped silently, not surfaced
   anywhere — same rule as an unmatched `Defendable` in the
   Battle/Defenses story. Flag it back if one of these three (or another
   gap) turns up for real.
2. **A truncated PDF export sets `manualReview`.** D&D Beyond hard-cuts
   the underlying `ProficienciesLang` field once a character has enough
   proficiencies, with no marker in the file. If import detects this
   (the last entry of the last section doesn't cleanly match a known
   value), `character.manualReview` is set `true` and
   `manualReviewReason` describes the dropped trailing fragment — same
   flag MUSYNC-99's spellcasting-token-mismatch case already uses. If
   *both* conditions ever fire on the same character, only the
   more-recent reason string survives (the field is a single `String`,
   not a list) — `manualReview: true` itself is still reliable either
   way, just not the specific reason text.

## 3. List skill definitions

```
GET /api/skill-definitions
```

Added for MUSYNC-182 (the DM-Space Effect editor's skill picker, so a
`ModificationEffect` targeting `SKILL` can be built against real skill
data instead of a hardcoded list) — not tied to a specific character or
import stage, included here because `SkillDefinition` is this domain's
entity.

`200 OK` with every seeded `SkillDefinition`, sorted alphabetically by
name — an empty array if none are seeded yet, never a 404:

```json
[
  { "id": 3, "name": "Acrobatics", "mainAbility": "DEX" },
  { "id": 9, "name": "Athletics", "mainAbility": "STR" }
]
```

**No `campaignId` and no `userId` query param** — unlike every other
endpoint in this API. `SkillDefinition` is global reference data (no
`campaignId` column; the seeded 18 standard skills are identical for
every campaign and every player), so there is nothing to scope by
campaign or authorize by DM/membership against. The route is still
behind the standard `Authorization: Bearer <jwt>` header like every
`/api/**` route — any authenticated caller can list it.

## Open items for the FE worker to flag back if wrong

1. **No update/re-import semantics.** Uploading a second PDF for the same
   player creates a second, independent `Character` row. Flag if
   re-importing should instead update an existing character.
2. **No multi-character picker.** If the list endpoint above ever returns
   more than one character for a player, nothing in MUSYNC-103-106 says
   how to choose between them — flag it if that's needed now.
