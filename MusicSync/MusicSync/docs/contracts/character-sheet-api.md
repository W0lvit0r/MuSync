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
  "backgroundFeatures": [ { "name": "Shelter of the Faithful", "description": "..." } ],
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
  "proficiencyBonus": { "value": 3, "modifications": [] },

  "skills": [
    { "id": 10, "skillDefinitionId": 3, "skillName": "Stealth", "mainAbility": "DEX", "governingAbility": "DEX", "modifier": { "value": -2, "modifications": [] }, "views": ["COMBAT", "EXPLORATION"], "proficiency": "NONE", "disadvantage": false }
  ],
  "classes": [
    { "id": 4, "classId": 4, "className": "Cleric", "hitDie": "D8", "level": 5, "firstClass": true, "spellcasting": [
      { "id": 1, "name": "Cleric", "spellcastingAbility": "WIS", "spellSaveDC": 16, "spellAttackBonus": 8 }
    ] }
  ],

  "maxHp": { "value": 38, "modifications": [] },
  "currentHp": 31,
  "tempHp": 0,
  "initiative": { "value": 4, "modifications": [] },
  "armorClass": { "value": 16, "modifications": [] },
  "defenses": [{ "defenseType": "IMMUNITY", "defendable": "FRIGHTENED" }],
  "speeds": [{ "type": "WALKING", "value": 30, "modifications": [] }],
  "senses": [{ "type": "DARKVISION", "value": 60, "modifications": [] }],

  "passivePerception": { "value": 13, "modifications": [] },
  "passiveInsight": { "value": 11, "modifications": [] },
  "passiveInvestigation": { "value": 10, "modifications": [] },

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
  "carryingCapacity": 150,
  "pushDragLift": 300,
  "items": "// ... free-text inventory list",
  "attunedItems": "// ... free-text attuned-items list",

  "manualReview": false,
  "manualReviewReason": null
}
```

**Derived values (derived-sheet-values D9, breaking).** Every number on the
sheet is computed on read by `SheetCalculator` from the stored inputs plus
the passives of the character's active features (class, species, feats);
nothing is read back from the imported final values.

- `proficiencyBonus`, `maxHp`, `passivePerception`, `passiveInsight` and
  `passiveInvestigation` are now `{ value, modifications }` objects (were
  integers). `null` when not derivable (`maxHp` needs CON; a passive needs
  its skill row or the ability score). `proficiencyBonus` is always present
  (level-based, 2 + (total level - 1) / 4).
- Modification entries now also carry `origin: "PASSIVE"` for contributions
  from features, with `label` naming the source; stored ones keep `MANUAL`.
- Saving throws, skill modifiers, initiative, AC, speeds and senses keep
  their shapes but are derived. `savingThrow*Proficient` is the stored flag
  OR the first class's saves; `skills[].proficiency` is the highest of the
  stored level and any feature grant; the four proficiency sets are the
  stored set plus feature grants; `size` falls back to the species' only
  size. Unarmored AC is 10 + DEX modifier; max HP uses the fixed average per
  level (first class's level 1 is a full die) plus CON per level.
- `classes[].firstClass` (new) marks the one entry treated as the first
  class.
- `carryingCapacity` and `pushDragLift` (new, integers, `null` without STR):
  STR x 15 and STR x 30, scaled by size (Tiny half, Large x2, Huge x4,
  Gargantuan x8). They replace `encumberedWeight` and `pushWeight`, which
  are **removed** from the payload; `carriedWeight` is unchanged.

`strain`, `tenacity`, `deathSaveSuccesses`, `deathSaveFailures` are always
present with their default values (never imported this epic — see the
design doc's scope section). `strain` and `tenacity` are still read-only
here — making them writable is MUSYNC-258, not this epic. `conditions` is
**no longer never-written**: MUSYNC-257 added the write routes in section
4 below, so a character's `conditions` array can now hold values a player
or DM applied by hand, in addition to whatever it held at import (nothing
imports it either).

**`classes[].classId`/`hitDie`/`className` (class-model-merge).** Each
class entry (one `character_classes`/`Class` row per multiclass level, `id`
above) can link to one `Class` from `classes-api.md` — global (SRD) or
this campaign's own homebrew, both the same entity since the merge.
`classes[].classId` is that link's id, `null` when the importer found no
match at all (see the D8 resolution order below) or when the entry hasn't
been (re)linked since. `classes[].hitDie` always comes from the **linked**
class — there is no separate stored `hitDie` on the character entry
itself, so `hitDie` is `null` whenever `classId` is, and changes if the DM
later relinks the entry to a different class (e.g. via `PUT
/{campaignId}/class-entries/{entryId}` in `classes-api.md`).
`classes[].className` is `Class.displayName()` — the **linked** class's
name if `classId` is set, otherwise the class name exactly as parsed from
the PDF (BE-3, kept on the entry for provenance regardless of whether
anything matched), so an entry with no match still has something to
display. `V17` backfilled that parsed name as `NULL` for every
pre-existing `character_classes` row (the value was never stored before
BE-3, so there is nothing to recover), so a homebrew class entry imported
before BE-3 and never since relinked still returns `className: null`.
Callers must null-check `className` rather than assume the fallback
always fires. When a class *is* linked, `className` is always that
class's current name (the canonical spelling, and it moves if the DM
renames the class later), even if it differs from what the PDF's own text
said.

**D8 PDF-import resolution order (`ClassSpellcastingImporter`).** For each
class segment parsed off the PDF's `CLASS  LEVEL` field (e.g. `"Cleric
5"`), the importer tries to link it to a `Class` in the character's
campaign, in this order, using the same case-insensitive/trimmed name
comparison as everywhere else (`ClassNames.normalize`):

1. **An exact-name homebrew class in this campaign.** Covers a fully
   custom class (e.g. a DM-authored "Blood Hunter") as well as the literal
   edge case of a homebrew class whose name matches verbatim, including
   its suffix (e.g. one actually named "Cleric (Homebrew)" on the PDF
   itself).
2. **Otherwise, a global (SRD) class with this name** (e.g. "Cleric"
   matches the seeded global Cleric) — but if a homebrew class in this
   campaign **replaces** that global class (D8's `replacesClassId`, set
   via `PUT /{campaignId}/classes/{classId}/replaces`), the entry links to
   that homebrew replacement instead of the global class itself. This is
   how the seeded "Barbarian (Homebrew)" (see `classes-api.md`'s Seeded
   reference data) ends up linked from a PDF that just says "Barbarian".
3. **No match at either step** — the entry's `classId` stays `null` and
   `name` (so `className`) keeps the raw parsed text. This is never an
   import failure; the character still imports, just unlinked. A DM
   creating a matching class later can repair it via the back-link logic
   on `POST /{campaignId}/classes` (`classes-api.md` section 3) or by
   assigning the entry directly through `PUT
   /{campaignId}/class-entries/{entryId}`.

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

## 4. Character conditions (MUSYNC-257)

See `docs/superpowers/specs/2026-09-19-character-sheet-conditions-backend-design.md`
for the full design. This is the character sheet's first write route —
before this, `CharacterController` exposed only the list and import routes
above.

### 4a. Read a character's conditions

```
GET /api/{campaignId}/characters/{characterId}/conditions?userId={callerId}
```

A character-scoped projection, exactly like the Battle-View's `/actions`
route (BE-4, MUSYNC-231) — same owner-or-DM permission gate, same
"classes API stays DM-only, this per-character view is the only thing the
frontend reads" rule. `403 {"message": "only the character's owner or the
campaign's DM can view this character's conditions"}` for anyone else.

`200 OK` with one row per `Conditions` constant **except `EXHAUSTION`**
(see below) — the whole vocabulary, not just the applied ones, so the
frontend can bucket without holding its own list of what exists:

```json
[
  {
    "condition": "FRIGHTENED",
    "applied": true,
    "source": "FEATURE",
    "sourceFeatureId": 42,
    "sourceFeatureName": "Rage",
    "sourceClassName": "Barbarian",
    "immune": false,
    "immuneSource": null
  },
  {
    "condition": "CHARMED",
    "applied": false,
    "source": null,
    "sourceFeatureId": null,
    "sourceFeatureName": null,
    "sourceClassName": null,
    "immune": true,
    "immuneSource": "DEFENSE"
  },
  {
    "condition": "PRONE",
    "applied": true,
    "source": "MANUAL",
    "sourceFeatureId": null,
    "sourceFeatureName": null,
    "sourceClassName": null,
    "immune": false,
    "immuneSource": null
  }
]
```

`CharacterConditionDTO`. `source` is `"MANUAL"` or `"FEATURE"`, null
exactly when `applied` is false. `immuneSource` is `"DEFENSE"` or
`"FEATURE"`, null exactly when `immune` is false. `sourceClassName` is the
**linked class's** name (global or homebrew, since class-model-merge —
whichever `Class` the character's class entry is linked to), not the
character's parsed class name — same choice BE-4 made for
`CharacterActionDTO.className`.

Derivation rules, all lifted from `CharacterActionService` rather than
reinvented:

- A condition is `applied` if it's in `character.conditions` (`MANUAL`) or
  granted by a linked class's Feature's Passive (`FEATURE`, via a
  `ConditionEffect` with `mode: APPLY`). When both are true, `FEATURE`
  wins — the player must not get an unapply control the write route would
  then reject.
- A class entry's own `level` gates its own Features
  (`feature.level <= entry.level`); a multiclassed character is filtered
  per entry, never by another entry's level. A null `entry.level` grants
  nothing (the importer leaves it null when the PDF's level text won't
  parse — guessing 1 would silently grant conditions the character may
  not have). An entry with no linked campaign class contributes nothing.
- When more than one Feature grants the same condition, the lowest
  `(level, featureId)` is reported as the source.
- `immune` is true if `character.defenses` has an `IMMUNITY` `DefenseEntry`
  for this condition, or a linked Feature's Passive has a `ConditionEffect`
  with `mode: IMMUNE` for it (same level filter as above). When both apply,
  `immuneSource` is `"DEFENSE"` — the character's own sheet data, the more
  stable of the two.
- Immunity never clears `applied` — a character can be immune and still
  have the condition recorded; hiding that would make a stuck condition
  undiagnosable.

**`EXHAUSTION` is absent from this response.** It stays in the
`Conditions` enum (it's also a `Defendables` value written by
`BattleDefensesImporter`, and it backs the DM's condition-effect dropdown)
and it's still present in `GET /api/conditions` below — only this
character-scoped projection filters it out, because Strain/Tenacity's
relationship to it isn't settled yet. An `EXHAUSTION` already sitting in
`character_conditions` (only possible from hand-inserted data) is simply
not shown, not deleted.

**Query cost.** The read is bounded regardless of how many classes a
character has linked — see `InventoryListQueryCountTest.
theConditionsProjectionTakesTheSameNumberOfStatementsForOneAndTwoClasses`.
`CharacterClassEntryRepository.findLinkedEntriesWithConditionEffects`
fetch-joins entries → campaign class → features in one query;
`findPassivesWithConditionEffectsByFeatureIds` loads passives +
condition effects for those features in a second, keyed by feature id so
it costs the same one round trip whether or not any feature actually has
a passive. They're two queries, not one, because fetch-joining
`Feature.passives` and `Passive.conditionEffects` (or `CharacterClass.
features` and `Feature.passives`) together in a single JPQL query throws
`MultipleBagFetchException` — both are un-ordered `List` collections, and
switching either to `Set` was rejected because it would change
`CharacterActionService`'s ordering guarantees (BE-4).

### 4b. Apply and unapply a condition

```
PUT    /api/{campaignId}/characters/{characterId}/conditions/{condition}?userId={callerId}
DELETE /api/{campaignId}/characters/{characterId}/conditions/{condition}?userId={callerId}
```

Same owner-or-DM permission. Both idempotent — applying an applied
condition or unapplying an unapplied one is `200`, not an error. Both
return the **full projection** from 4a, not just the changed row, so the
frontend re-renders from one authoritative response.

Per-condition rather than a whole-set `PUT`: the player and the DM can
both toggle concurrently, and a whole-set write would make every save a
last-writer-wins clobber of the other party's change.

`{condition}` is matched with `Conditions.valueOf(...)`, so it's
case-sensitive uppercase (`PRONE`, not `prone` or `Prone`) — a
non-matching value, including a differently-cased one, gets the
"Unknown `{condition}`" `400` below, not a case-insensitive match.

| Case | Response |
|---|---|
| Unknown `{condition}` | `400 {"message": "..."}` |
| `EXHAUSTION` | `400 {"message": "EXHAUSTION is not trackable yet"}` — filtered from the read, so a write would create a row nothing displays |
| Caller is neither owner nor DM | `403` |
| Campaign or character not found | `404`, campaign checked first |
| `PUT` of a condition the character is immune to | `409 {"message": "..."}` |
| `DELETE` of a Feature-granted condition | `409 {"message": "..."}` |

The frontend disables the controls for the last two cases, but that's a
UI convenience, not the authorization boundary — both are enforced here
regardless. Note the asymmetry: `DELETE` of a condition that's both
manually applied *and* Feature-granted is still rejected with `409` —
there's no "remove only my manual copy," and no need for one, since the
condition is applied either way.

**`PUT` of an already Feature-granted condition is also a no-op**, not an
error: when the row is already `applied: true` / `source: "FEATURE"` (and
the character isn't immune, so neither 409 above fires), the write is
skipped and the response is `200` with the unchanged projection — nothing
is added to `character.conditions`. Without this, the write would create a
manual row underneath the Feature-granted one that `DELETE` could never
remove (it hits the Feature-granted `409` above), stranding a condition
nobody applied if the Feature is later taken away.

### 4c. Condition descriptions (reference data)

```
GET /api/conditions
```

Global reference data — no `campaignId`, no `userId` — the same shape as
`GET /api/skill-definitions` and `GET /api/proficiencies/labels`. `200 OK`
with every `Conditions` value, **including `EXHAUSTION`** (this endpoint
describes the vocabulary; filtering it is the character projection's job,
not the dictionary's):

```json
[{ "condition": "BLINDED", "label": "Blinded", "description": "..." }]
```

`ConditionDefinitionDTO`, served from a `condition_definitions` table
seeded at `ApplicationReadyEvent` by `ConditionDefinitionSeeder`
(`CharacterSheet/startup`), idempotent by "only insert when the table is
empty" — same pattern as `SkillDefinitionSeeder`.

**Licensing note.** The fifteen descriptions are original prose written
for this project, summarizing each condition's mechanical effect in our
own words — no Player's Handbook or SRD text is reproduced or quoted
anywhere in the seeder, so no CC-BY attribution is required or shipped.
(An earlier draft of this design called for SRD 5.1 wording plus a
CC-BY-4.0 attribution notice; that was superseded during implementation
in favor of original summaries, precisely to avoid owing an attribution
the app doesn't carry.) If this project later chooses to switch to
licensed SRD wording, that's a data-only change to
`ConditionDefinitionSeeder.defaults()` — but it must add a CC-BY-4.0
attribution notice somewhere the user can see it (e.g. an About/Credits
screen) in the same change, not as a follow-up.

## 5. Character creation

See `docs/superpowers/specs/2026-10-01-character-creation-part-a-design.md`.

### 5a. Creation catalogue

```
GET /api/{campaignId}/character-catalog?userId={userId}
```

What the character editor needs to offer class and species choices.
Readable by **every member of the campaign** (the DM-space list routes
under `/classes` and `/species` stay DM-only). Read-only.

- `404` — unknown campaign.
- `403 {"message":"only members of this campaign can create characters"}`
  — the user is not a member of the campaign.
- `200` — the body below.

```json
{
  "classes": [
    {
      "id": 4, "name": "Fighter", "homebrew": false, "hitDie": "D10",
      "subclassChoiceLevel": 3, "replacedById": null,
      "features": [ { "id": 11, "name": "Second Wind", "level": 1, "kind": "GRANTED" } ],
      "subclasses": [
        { "id": 2, "name": "Champion", "homebrew": false, "features": [] }
      ]
    }
  ],
  "species": [
    { "id": 7, "name": "Dwarf", "homebrew": false, "parentId": null,
      "selectable": false, "sizes": [], "features": [] },
    { "id": 8, "name": "Hill Dwarf", "homebrew": false, "parentId": 7,
      "selectable": true, "sizes": ["MEDIUM"], "features": [] }
  ],
  "skills": [ { "id": 1, "name": "Athletics" }, { "id": 5, "name": "Stealth" } ],
  "feats": [
    { "id": 3, "name": "Heavy Armor Master", "homebrew": false, "description": "...",
      "repeatable": false,
      "prerequisites": [ { "id": 9, "type": "PROFICIENCY", "value": null, "abilities": [],
                           "proficiencyCategory": "ARMOR", "proficiencyValue": "HEAVY_ARMOR",
                           "requiredFeatId": null, "requiredFeatName": null, "text": null } ],
      "features": [] }
  ]
}
```

(B2b) Classes and subclasses also carry `spellcaster`, species carry
`spellcaster` (see Rules).

(`features[]` entries are the full `FeatureDTO` shape used by the `/classes`
routes; abbreviated above.)

Rules:

- **Classes** are the global classes plus this campaign's homebrew classes
  (`homebrew: true`): globals by name, then the campaign's classes by name. A global class that
  the campaign replaces with a homebrew class (`replacesClass`) **is still
  listed** and carries `replacedById` = the id of that homebrew class
  (amended P2; `null` on every other class). It stays so a character already
  linked to it remains valid (the validator accepts any global); the editor
  does not offer it for new picks, where the homebrew class stands in for it,
  as in PDF import.
- `subclassChoiceLevel` is the level of the class's Subclass Selection
  feature, or `null` when the class has none.
- **Subclasses** per class are the class's effective set (P5): its own
  global and campaign subclasses, plus, for a homebrew class that replaces a
  global one and has its own Subclass Selection, the replaced class's
  subclasses (inherited). Other campaigns' homebrew subclasses never appear.
- **Species** are the global species followed by this campaign's homebrew
  species. `selectable` is true only for a leaf (a species with no
  subspecies); a parent such as Dwarf is listed for grouping but cannot be
  picked. `parentId` is null on a top-level species. `sizes` is sorted.
- Features are ordered by level, then id.
- **Skills** (B1 P2) are the standard skills: the skill definitions with at
  least one sheet view, sorted by name. "Any skill" and "unknown skill" in a
  skill choice mean this list. `features[]` entries also carry the choice
  fields `allowedValues` (tool/language/... values), `allowedSkillIds`,
  `proficiencyLevel`, `classScope` and `requiresProficiency`.
- **Feats** (B2b) are the feats the campaign can see: the global feats, then
  the campaign's homebrew feats (`homebrew: true`), each in id order; other
  campaigns' feats never appear. `prerequisites` and `features` have the same
  shape as the DM feat routes (`FeatPrerequisiteDTO`, `FeatureDTO` trees with
  options and nested choices; `FeatureDTO` carries `secondProficiencyCategory`
  and `grantsSavingThrow`). The client mirrors the prerequisite check from
  this list and the draft.
- **`spellcaster`** (B2b P2/P3): on a class or subclass, its caster
  progression is set and not `NONE`; on a species, it has at least one
  spellcasting ability. Used by the client's "spellcasting" prerequisite.
- **Spell numbers** (B3b P4): a class and a subclass also carry
  `spellLimits`, `preparedFormula` and `spellcastingAbility`; a subclass
  also carries `spellListClassId` (the class whose spell list it uses, or
  `null` for its parent class's).
  - `spellLimits` is 20 rows `{ level, cantrips, spells, maxSpellLevel }`
    (levels 1..20), or `[]`. `cantrips`/`spells` are `null` when the tables
    have no row for that level (unknown, not zero); `spells` is always `null`
    for a class with a `preparedFormula`. `maxSpellLevel` is the highest spell
    level cast at that level under the single-class rounding (the pact slot
    level for a warlock-style class), `0` for none.
  - A class has rows when it casts (`spellcaster` is true), else `[]`.
  - A subclass's rows are what the save enforces for a class entry of the
    class it is listed under with that subclass; they do not depend on its
    `spellcaster` flag. It has rows when its caster progression is set
    (an explicit "no casting" included) or it has at least one number row of
    its own; otherwise `[]`, and the client uses the class's rows, which is
    the same thing. In its rows:
    - `cantrips`/`spells` of a level are the subclass's own number row for
      that level; a level it has no row for gives the class's own number
      (`null` only when the class has no row for it either);
    - `maxSpellLevel` follows the subclass's caster progression when it is
      set, else the class's. A subclass set to "no casting" therefore has 20
      rows with `maxSpellLevel` `0` (and the class's cantrip numbers).
  - `preparedFormula` is how the class computes the spells it prepares:
    `LEVEL` (ability modifier + level; cleric, druid, wizard, and a class
    replacing one), `HALF_DOWN` (paladin), `HALF_UP` (artificer) or `NONE`
    (the number is read from the table). A subclass carries its class's.
  - `spellcastingAbility` is the definition's own (class or subclass); a
    character's imported spellcasting row is not applied here.

- `backgrounds` (Part C2): the backgrounds the campaign can see, globals then
  its homebrew, each in id order; another campaign's are absent.

  ```json
  { "id": 2, "name": "Acolyte", "homebrew": false, "description": "...", "gold": 15,
    "features": [ { "id": 40, "name": "Shelter of the Faithful", "level": 1, "kind": "GRANTED" } ],
    "equipment": [
      { "quantity": 1, "label": null, "items": [ { "id": 7, "name": "Prayer book" } ] },
      { "quantity": 1, "label": "a gaming set", "items": [ { "id": 8, "name": "Dice" }, { "id": 9, "name": "Cards" } ] }
    ] }
  ```

  `features` are mapped as a class's. `equipment` is in row order, the order of
  a draft's `background.equipmentItemIds`; one item is fixed, several are a
  choice of one. A row has no id (it is not stable).

### 5a-2. Spell list for the editor (B3a)

```
GET /api/{campaignId}/character-catalog/spells?userId={userId}
```

Campaign members only (`403` for anyone else, `404` for an unknown
campaign). A JSON array of the spells the campaign can see -- every global
spell plus the campaign's own homebrew spells, never another campaign's --
sorted by level, then name:

```json
[{ "id": 12, "name": "Fire Bolt", "level": 0, "school": "EVOCATION",
   "ritual": false, "attackRoll": true, "homebrew": false,
   "concentration": false, "classIds": [3, 41] }]
```

`concentration` (B3b) is whether the spell needs concentration.

`classIds` are the classes whose list holds the spell in this campaign: the
seeded standard class lists, the classes of the campaign's DM spell lists
that hold it, and every homebrew class of the campaign that replaces one of
those. A client fit check is `classIds.includes(choice.spellClassId)`.

### 5a-3. One spell in full (B3b)

```
GET /api/{campaignId}/character-catalog/spells/{spellId}?userId={userId}
```

Campaign members only (`403` for anyone else, `404` for an unknown campaign).
Returns the full `SpellDTO` (the same shape as the DM spell routes) for a
global spell or one of the campaign's own homebrew spells. `404` for an
unknown spell id and for another campaign's homebrew spell.

### 5b. Create a character

```
POST /api/{campaignId}/characters/native?userId={userId}
```

Creates a native character owned by `userId` from a whole editor draft.
Any member of the campaign may create one. Only the inputs are stored;
every sheet value (proficiency bonus, HP, AC, saves, ...) is derived on read,
so the response is the derived sheet, same shape as `GET` of a character.

Request body (`CharacterDraftDTO`):

```json
{
  "name": "Thorin", "age": "195", "faith": null, "hair": null, "skin": null,
  "eyes": null, "height": null, "weight": null, "gender": null,
  "alignment": "LAWFUL_GOOD",
  "abilities": { "STR": 15, "DEX": 10, "CON": 14, "INT": 10, "WIS": 12, "CHA": 8 },
  "classes": [ { "classId": 4, "level": 3, "subclassId": 2, "spellIds": [112, 87] } ],
  "speciesId": 8,
  "size": null,
  "picks": [
    { "featureId": 21, "optionIds": [22], "values": [], "skillIds": [], "abilities": [] },
    { "featureId": 30, "optionIds": [], "values": [], "skillIds": [1, 5], "abilities": [] },
    { "featureId": 41, "optionIds": [], "values": ["SMITHS_TOOLS"], "skillIds": [], "abilities": [] },
    { "featureId": 52, "optionIds": [], "values": [], "skillIds": [], "abilities": ["STR", "STR"] },
    { "featureId": 57, "optionIds": [], "values": [], "skillIds": [], "abilities": [], "spellIds": [112, 87] }
  ],
  "feats": [
    { "id": null, "featId": 3, "choiceFeatureId": 60,
      "picks": [ { "featureId": 61, "optionIds": [], "values": [], "skillIds": [], "abilities": ["CON"] } ] }
  ],
  "spellPicks": true,
  "background": {
    "backgroundId": 2,
    "replacements": [
      { "replacedSkillId": 1, "replacedTool": null, "replacementSkillId": 5, "replacementTool": null },
      { "replacedSkillId": null, "replacedTool": "SMITHS_TOOLS", "replacementSkillId": null, "replacementTool": "MASONS_TOOLS" }
    ],
    "equipmentItemIds": [7, null]
  }
}
```

- `background` (Part C2): **absent or `null`** leaves the link, the background
  text, the replacements and the items alone (older clients); the stored link's
  choices stay open for `picks`. Present with `backgroundId: null` means no
  background. See "Background validation" below.
  - Saving: picking sets the `background` text to the background's name;
    `backgroundId: null` clears the text only if a background was linked (a
    character never linked keeps its PDF text). `replacements` replace the stored
    ones and go with the link. On a switch or a clear the old background's picks
    go too, even with `picks: null`. With `background` absent, stored picks of the
    linked background that `picks` does not name stay.
  - Items and gold: only on the save that sets or changes the background, and
    only on a character that was not imported. What is left of the old
    background's inventory rows is removed; all coins stay; the new background's
    items are added, and its gold only the first time the character takes that
    background (V46 records it; switching back, or clearing and picking it
    again, adds no gold). A fixed row (one item) is always granted, whatever
    its `equipmentItemIds` entry says; a choice row with `null` grants nothing. An
    attunable item gets one entry per copy. Inventory entries a background granted
    never stack with others: the player's own stack of that item is a second entry
    and is never removed. Moved to the party, they become ordinary party items.
- `spellPicks` (B3a, boolean, **absent = `false`**): the client knows spell
  picks -- it sends `spellIds` and the spellcasting ability picked among
  several, on the character's own `picks` and on each feat's. Every current
  client sends `true`; then `picks` and a feat's `picks` replace the stored
  ones exactly as described below. Without it (a client built before B3a,
  which strips those choices from its draft) the replace leaves two kinds of
  stored picks alone when the draft names no pick of that kind for their
  choice: a stored **spell pick** (no `spellIds` for its choice) and a stored
  **spellcasting-ability pick of a choice with several allowed abilities** (no
  `abilities` for its choice). They keep their rows, and nothing is validated
  for them being absent. What such a client does send for one of those choices
  is validated and applied as usual (it replaces that choice's stored picks of
  that kind). A kept pick still goes when its choice is no longer open on the
  saved character -- the level was lowered, its option unpicked, its class,
  species or feat removed, or the feat on its row replaced. Every other pick
  kind (options, proficiency values, skills, score-increase abilities) and the
  feat rows themselves follow the draft with or without the flag.
- `classes[].spellIds` (B3b): the spells chosen through that class entry --
  its cantrips and its known or prepared spells, one list of spell ids.
  **Absent (or `null`) leaves that entry's stored spells alone and skips
  their validation** (a client built before B3b never sends it); `[]` means
  none. A sent list is validated and saved as described under "Spell
  validation" below.
  An entry that does not cast must send no list or `[]`.
- `picks` (B1): the choices of the draft's class, subclass and species features,
  one entry per choice feature, with option ids, proficiency values (tool,
  language, ...), skill ids, (B2a) abilities or (B3a) spell ids. `spellIds`
  (absent = none) are the spells picked in a spell choice, in pick order; each
  is stored as its own pick row, so an unchanged spell keeps its row. A
  spellcasting-ability choice with **several** allowed abilities is picked
  with `abilities` like a score choice (one pick); one with exactly one
  allowed ability is not a choice of the draft. `abilities` are strings
  (`"STR"`, `"DEX"`, `"CON"`, `"INT"`, `"WIS"`, `"CHA"`) so an unknown value
  gets the validator's `Unknown ability.` instead of a JSON `400`; the list is
  ordered and a repeat is allowed where the choice permits it (P5). An ability
  choice is stored as a whole list: an unchanged list keeps its rows, a changed
  one is replaced (P9). **P6: `picks: null` (or absent) leaves the
  stored picks alone and skips pick validation; `picks: []` clears them.**
  The sent picks replace the stored ones; a pick that stays keeps its row. A
  removed class takes its picks with it: a draft that drops a class but keeps
  that class's picks is rejected (see "Pick validation" below). On create,
  absent and `[]` both mean no picks. Entries without any value are ignored.
- Saving a skill pick ensures the character has a skill row for that skill
  (unproficient, governed by the skill's main ability), so the grant lands.
- `feats` (B2b): the character's feats, one entry per feat. `id` is the
  stored feat row (`null` for a new feat), `featId` the catalogue feat
  (`null` only to keep a PDF feat the import did not find in the catalogue,
  P10), `choiceFeatureId` the FEAT choice it fills (`null` = not attached;
  only imported characters may have unattached feats), `picks` the feat's own
  picks in the `picks` shape. **`feats: null` (or absent) leaves the stored
  feats alone and skips feat validation; `feats: []` removes them all.** The
  stored rows follow the list: a row no entry names is removed (with its picks
  and use counters); a kept row keeps its id, its use counters and its
  unchanged picks; an entry whose `featId` differs from its row's feat
  replaces the feat on that row and drops the old feat's picks.
- A feat's `picks` cover options, "+1" abilities (`SCORE_INCREASE` choices),
  proficiencies (P7) and, since B3a (P6), spells (`spellIds`) and a
  spellcasting ability with several allowed abilities (`abilities`). They
  replace the row's stored picks of those kinds (an unchanged pick keeps its
  row; an ability list per choice is replaced as a whole when it changed): a
  stored spell pick the entry does not send is removed (with `spellPicks`
  `true`; see `spellPicks` above for a draft without it). Every pick of a
  choice that is no longer active (its option was unpicked) is deleted. A
  spellcasting-ability choice with exactly one allowed ability is filled by
  the server (F10); that pick is never sent and never touched while its
  choice is active. A feat's skill pick ensures a skill row as above.
  **An entry's `picks: null` (or absent) leaves its stored row's picks alone;
  `picks: []` clears them.** On a new entry (or one whose `featId` changes
  the row's feat) `null` means `[]`.
- **Prerequisites (P1).** The draft is validated structurally first, then
  applied; then every feat that is **new in this save** (a new entry, or a row
  whose feat changed) must meet its prerequisites on the derived character
  without that feat's own effects (total level, derived scores, derived armor /
  weapon / tool proficiencies, spellcasting, other feats). A raise of a score
  in the same draft counts. On failure the response is the usual `400` with
  `{ "tab": "FEATS", "field": "feats[<index>]", "message": "You don't meet this feat's prerequisites." }`
  and the whole save is rolled back: nothing of the draft is stored (on create,
  no character). A feat the character already had is never rejected for its
  prerequisites (F5); the editor data lists what it no longer meets.
- Removing a PDF feat removes its effects (a "+1" lowers the score); the
  import adjustments are not re-targeted (F14).
- `classes[0]` is the first class (it grants the saving-throw proficiencies);
  the order of the rest is not stored.
- `size` is required only when the species allows several sizes; a species
  with exactly one size sets it automatically.
- Every standard skill is added unproficient; no adjustments are created.

Responses:

- `201` — the created character (`CharacterDTO`).
- `400` — the draft is invalid. Every problem is reported at once:

```json
{
  "message": "The character has 2 problem(s).",
  "fieldErrors": [
    { "tab": "GENERAL", "field": "name", "message": "Name is required." },
    { "tab": "CLASS", "field": "classes[0].level", "message": "Level must be between 1 and 20." }
  ]
}
```

  `tab` is one of `GENERAL`, `CLASS`, `SPECIES`, `ABILITIES`, `FEATS`,
  `SPELLS`, `BACKGROUND`. Pick errors are described under "Pick validation"
  below, feat errors under "Feat validation", errors of the chosen spells under
  "Spell validation", background errors under "Background validation". General text
  fields (name, age, faith, hair, skin, eyes, height, weight, gender) are
  limited to 255 characters (`Max 255 characters.`); a missing class entry
  in the list is reported as `Unknown class.`.
- `403 {"message":"only members of this campaign can create characters"}` —
  the user is not a member.
- `404` — unknown campaign.

### 5c. Load a character for editing

```
GET /api/{campaignId}/characters/{characterId}/editor?userId={userId}
```

Returns the stored inputs the editor prefills from (base ability scores, never
derived values). Only the character's owner or the campaign's DM.

```json
{
  "id": 12, "campaignId": 4, "ownerId": 9,
  "name": "Thorin", "age": "195", "faith": null, "hair": null, "skin": null,
  "eyes": null, "height": null, "weight": null, "gender": null,
  "alignment": "LAWFUL_GOOD",
  "abilities": { "STR": 15, "DEX": 10, "CON": 14, "INT": 10, "WIS": 12, "CHA": 8 },
  "classes": [ { "classId": 4, "level": 3, "subclassId": 2, "spellIds": [87, 112] } ],
  "speciesId": 8, "size": "MEDIUM",
  "adjustments": [ { "kind": "VALUE", "id": 31, "target": "ARMOR_CLASS", "value": 11 } ],
  "unlinkedClassNames": [ "Artificer" ],
  "picks": [ { "featureId": 21, "optionIds": [22], "values": [], "skillIds": [], "abilities": [] } ],
  "proficientSkillIds": [ 1, 7 ],
  "imported": false,
  "featScoreIncreases": [ { "featName": "Resilient", "ability": "CON", "amount": 1 } ],
  "feats": [
    { "id": 70, "featId": 3, "featName": "Resilient", "choiceFeatureId": 60,
      "picks": [ { "featureId": 61, "optionIds": [], "values": [], "skillIds": [], "abilities": ["CON"] } ],
      "unmetPrerequisites": [] },
    { "id": 71, "featId": null, "featName": "Dragon Hide (PDF)", "choiceFeatureId": null,
      "picks": [], "unmetPrerequisites": [] }
  ],
  "storedProficiencies": { "armor": ["LIGHT_ARMOR"], "weapons": [], "tools": ["SMITHS_TOOLS"] },
  "importedSpellcasting": false,
  "unlinkedClassLevels": 3,
  "manualScoreBonuses": { "STR": 2 },
  "spellcastingAbilities": { "4": "INT" },
  "spellsChosenElsewhere": { "87": "", "140": "Artificer" },
  "background": {
    "backgroundId": 2,
    "replacements": [ { "replacedSkillId": 1, "replacedTool": null, "replacementSkillId": 5, "replacementTool": null } ],
    "equipmentItemIds": []
  },
  "backgroundText": "Sailor",
  "backgroundsWithGold": [2]
}
```

- `backgroundText` (Part C2) is the stored background text: the PDF's, or the
  linked background's name. Read-only in the editor; shown while nothing is
  linked.
- `backgroundsWithGold` (V46) lists, sorted, the ids of the backgrounds the
  character has received gold from; picking one of them again adds its items
  but no gold. Always `[]` for an imported character.
- `proficientSkillIds` does not include replacement skills: they count only
  while the background is linked, so the client adds `background.replacements`.
- `background` (Part C2) is the linked background and its replacements;
  `backgroundId` is `null` and `replacements` `[]` without a link (a background
  only read from a PDF is text). `equipmentItemIds` is always `[]`: the choices
  are made once, on the Finish that grants the items. The client computes the
  duplicates from the draft.

- `classes[].spellIds` (B3b) are the entry's **stored chosen spells**: the
  character's spell rows that are switched on (`prepared`) and belong to the
  class entry linked to that class, ordered by spell level, then name, then
  id. Always a list (`[]` when there are none). Switched-off rows, rows
  without a class and rows of an unlinked class entry are not included and
  are never touched by the editor. This list is the client's baseline for
  "existing": a spell in it is exempt from the spell validation when it is
  sent back.
- `spellcastingAbilities` (B3b) maps a class id to the ability that class
  entry casts with, for the linked entries that have one: the imported
  spellcasting row's ability when the entry has one, else the linked
  subclass's, else the linked class's. Entries that do not cast are left out.
  The client uses it while the entry's subclass is unchanged, and the
  catalogue's `spellcastingAbility` (subclass first, then class) otherwise.
- `spellsChosenElsewhere` (B3b) maps a spell id to where the character has
  already chosen that spell outside the class entries the editor manages: the
  stored switched-on (`prepared`) spell rows that have no class entry (value
  `""`) or sit on an unlinked class entry (value: that entry's name, as in
  `unlinkedClassNames`). Switched-off rows and the rows of linked entries are
  not in it. These rows stay whatever the draft says, so the server rejects
  adding one of these spells to a class (rule 3 of "Spell validation"); the
  client mirrors that with this map: `""` gives `Already chosen without a
  class.`, a name gives `Already chosen through <name>.`.
- `feats` (B2b) are every stored feat row in position order, attached or not
  (the editor trims rows whose choice closed). `featId` is `null` for a PDF
  feat the import did not find in the catalogue; `featName` is the row's name
  (the PDF text for an imported feat). `picks` are the row's option, "+1"
  ability, proficiency and (B3a) spell picks and its picked spellcasting
  ability, grouped per choice in pick order, like `picks`; only the automatic
  spellcasting-ability pick of a choice with one allowed ability is left out
  (it cannot be sent). `unmetPrerequisites` are the prerequisite texts (`"STR 13+"`,
  `"spellcasting"`, `"proficiency with Medium Armor"`, `"level 4+"`,
  `"feat 'X'"`) the character no longer meets for that feat, evaluated as on
  save without the feat's own effects; empty for a PDF feat without a link.
- `storedProficiencies` (B2b P2) are the character's stored armor, weapon and
  tool proficiency sets (an imported character's PDF sets) as constant names,
  sorted; `importedSpellcasting` is `true` when a class entry carries imported
  spellcasting rows. Both feed the client's prerequisite mirror.
- `unlinkedClassLevels` (B2b) is the sum of the levels of the class entries
  without a linked class (they are not in `classes`, but count for a
  `"level N+"` prerequisite); `0` when there are none. `manualScoreBonuses`
  (B2b) maps an ability to the sum of the player's own BONUS rows on its score
  slot ("Imported adjustment" rows and SET_BASE / OVERRIDE rows are not
  counted); abilities with a sum of 0 are left out. Both feed the client's
  prerequisite mirror, which adds the bonuses after the cap at 20, as the
  derived score does. SET_BASE / OVERRIDE / non-flat score effects are not
  mirrored: the server stays authoritative.

- `imported` (B2a) is `true` for a character the PDF import created. Its
  stored scores (`abilities`) are the PDF's **final** numbers, so the increases
  of its linked species, picks and feats are offset by score adjustments (see
  `adjustments`); a native character's `abilities` are base scores and the
  increases add on top.
- `featScoreIncreases` (B2a) lists the "+1" picks of the character's linked
  feats, one row per increase (`amount` is always `1`; the same feat and
  ability may repeat), in feat order. `featName` is the linked feat's name.
  Empty when there are none. The draft cannot change them; they are part of
  the derived score, under the cap of 20.
- `picks` are the stored picks grouped by choice feature, in pick order (the
  order of the first stored pick of each feature).
- `proficientSkillIds` (B1 P3) are the skills the stored character is
  proficient in by its stored level (FULL or EXPERTISE) or by a feat grant,
  ids ascending. Class, subclass and species grants are not included; the
  client adds those of the draft itself. The server computes the same set on
  update (empty on create), so an Expertise pick on a skill the character is
  already proficient in is accepted.
- `classes` holds linked entries only: first class first, then by entry id.
  `unlinkedClassNames` lists imported entries with no matching class; they are
  shown read-only and an update never removes them.
- `adjustments` are the "Imported adjustment" rows a PDF import left.
  `kind` is `VALUE | SAVE | SKILL | SPEED | SENSE`; `target` is the slot name,
  ability, skill name, or speed/sense type. Ids are per table, so `(kind, id)`
  identifies a row. A player's own manual rows are not listed.
- **Score adjustments (B2a).** An imported character whose derived score
  would differ from its stored one has a `VALUE` row with `target`
  `STRENGTH | DEXTERITY | CONSTITUTION | INTELLIGENCE | WISDOM | CHARISMA`
  and the (usually negative) delta, e.g.
  `{ "kind": "VALUE", "id": 40, "target": "CONSTITUTION", "value": -2 }` for a
  hill dwarf. It is written at import, re-targeted when a DM changes a class,
  subclass or species link, and added once for existing imported characters by
  the import-adjustment backfill (version 2). A native character never has one.
- **The score rule (B2a).** A derived score is
  `base + capped sum + the player's own manual modifications`. The capped sum
  is the increases (flat `BONUS` effects of active features on the score, the
  ability picks, the feats' "+1" picks) **plus the score's "Imported
  adjustment" row**: a sum of zero or less is applied in full; a positive sum
  raises the score to at most 20 (`base >= 20 ? base : min(20, base + sum)`),
  and what is cut shows as one breakdown line `Maximum 20`. Every other manual
  modification applies after the cap; with an `OVERRIDE` there is no cap.
  The row therefore offsets the **whole** sum of the increases, also where the
  cap would have cut them: stored 16 or 19 with a +2 increase both get `-2`
  (derived 16 / 19); a stored score of 20 or more gets no row for a positive
  sum (increases have no effect there); a penalty is offset with a positive
  row. A pick saved later counts on top, up to 20: stored 18, species +2, row
  `-2`, a new +2 pick gives 20 (stored 19 gives 20 with `Maximum 20 -1`).
  Deleting the row with 5e lets the offset increases count:
  `min(20, stored + increases)`. The row never cancels the player's own
  manual modifications on the score: an imported character shows the stored
  score plus its own `BONUS` rows, and an own `SET_BASE` or `OVERRIDE` row
  decides the score.
- **Score breakdown labels (B2a).** On the sheet, the modifications of the six
  scores that come from features name their source: `<source name>: <label>`,
  e.g. `Hill Dwarf: Ability Score Increase` or
  `Fighter: Ability Score Improvement` (one line per `+1` pick), and just the
  source name when both are equal (a feat's "+1": `Resilient`). The source is
  the class, species or feat. Other values keep the effect's own label.
- `abilities` values are `null` when unknown.
- `403 {"message":"only the character's owner or the campaign's DM can edit this character"}`;
  `404` for an unknown campaign or character.

### 5d. Update a character

```
PUT /api/{campaignId}/characters/{characterId}?userId={userId}
```

Body is the same `CharacterDraftDTO` as 5b (the whole draft); same access
rule and `403`/`404` as 5c. `400` with `fieldErrors` as in 5b leaves the
character unchanged (also for a prerequisite failure or too many chosen
spells, found after the draft was applied: the save is rolled back). `200`
returns the derived sheet
(`CharacterDTO`).

- A class that stays keeps its entry row (its spell rows survive); a class
  the draft drops has its entry removed; unlinked imported entries are never
  removed. The first class follows `classes[0]`.
- Removing a class also deletes that entry's spell rows (`character_spells`);
  they are not left detached with a null class.
- A kept entry keeps its stored `name` and `subclassName` (an import's
  verbatim PDF text); `subclassName` changes only when a different subclass
  is linked.
- Ability scores must be 1 to 20, except that a stored score of 21 to 30 (from
  an import) is accepted while it is sent unchanged. Create always requires
  1 to 20.
- The species is re-linked (size check, spellcasting-ability pick) only when
  the species or any of the six scores changed, so an identical save adds no
  review note.
- **Adjustments stay fixed deltas (spec C8).** An update never re-targets the
  "Imported adjustment" rows, so after a level change an imported character's
  numbers move by the derived change while its deltas stay as they were. The
  owner removes a delta explicitly with 5e. This includes the score
  adjustments: an ability pick saved on an imported character raises its score
  by one on top of the stored (final) score, up to 20 (the score rule in 5c:
  the adjustment counts inside the cap, so it never swallows a new pick).

### Pick validation (create and update)

Runs only when `picks` is sent, and only when the draft has no `CLASS` or
`SPECIES` errors (P7); pick errors come last in `fieldErrors`. One error per
choice (P8: the first failing rule below). `field` is `picks[<featureId>]`;
`tab` is `CLASS` for a class or subclass choice, `SPECIES` for a species choice
and `BACKGROUND` for a choice of the draft's background (absent `background`:
the stored link's). A pick on a choice that is not open takes the tab of the
tree that owns the feature among the draft's species and background, `CLASS` if
unknown; so a pick of a background that is not chosen is `CLASS`.

| Order | Rule | Message |
|---|---|---|
| 1 | The choice is not open for this draft (level not reached, class scope, option not picked, or not pickable: B2a opens ability choices that increase scores, e.g. the nested choice of an Ability Score Improvement's "Ability Score Increase" option; B3a opens spell choices and a spellcasting-ability choice with several allowed abilities. A spellcasting-ability choice with one allowed ability is never pickable, and an OPTIONS choice whose every option nests such a choice is not either) | `This choice isn't available.` |
| 2 | More picks than the choice allows at that level (ability and spell picks count one each) | `Pick at most N.` |
| 3 | An option id that is not an option of the choice, or a value/skill/ability/spell sent to an OPTIONS choice | `Unknown option.` |
| 3 | A repeated option id | `This option is already picked.` |
| 3 | A skill id that is not a standard skill, a value that does not belong to the choice's category, or the wrong kind of pick for the choice (including an ability or a spell) | `Unknown proficiency.` |
| 3 | On an ability choice: a name that is not an ability, or an option/value/skill/spell pick | `Unknown ability.` |
| 3 | On a spell choice (B3a): a spell id the campaign cannot see (unknown, or another campaign's homebrew), or an option/value/skill/ability pick | `Unknown spell.` |
| 4 | Not in the choice's allowed list (when it has one); for an ability choice, not in its ability list; for a spell choice, a spell that does not fit it (see below) | `Not an allowed pick.` |
| 5 | A repeated value, skill id or spell id; an ability picked more than once on a choice that does not allow repeats, or more than twice on one that does | `This is already picked.` |
| 6 | An Expertise choice that requires proficiency, for a skill the draft is not proficient in (baseline, granted skills, skills picked in the draft's other open skill choices and in its active feats' skill choices -- the stored feats' when `feats` is null; two such Expertise choices do not justify each other). The same rule applies to a feat's own Expertise choice. | `You need proficiency in this skill first.` |

**Too few picks is never an error**: a choice may stay partly or fully open
and the character is still saved; only surplus picks are rejected, and the
sheet derivation ignores picks beyond the allowed count or of closed choices
(P10).

A `picks[...]` entry on a FEAT choice is answered with `Unknown option.`
(B2b P6): the feat goes in `feats`.

**A spell fits a spell choice (B3a S6)** when its level is exactly the
choice's `spellLevel`, it is a ritual if the choice is `ritualOnly`, it makes
an attack roll if the choice is `attackRollOnly`, and -- when the choice has a
`spellClassId` -- it is on that class's spell list in the campaign (the seeded
standard list, also through a homebrew class that replaces the standard one,
plus the campaign's DM spell lists). A choice without a class takes any spell
of the level. The same rule holds for class, subclass, species and feat
choices; the client mirrors it with the `classIds` of the spell list (5a-2).
Picked spells never count against a class's spell budgets.

### Background validation (create and update, Part C2)

Runs only when `background` is sent; `tab` is `BACKGROUND`. An unknown id also
holds back the pick and feat validation, as a bad class or species does. With
`backgroundId: null` nothing else is read.

| Field | Rule | Message |
|---|---|---|
| `background.backgroundId` | Not a global background or one of this campaign's | `Unknown background.` |
| `background.replacements[<i>]` | Not exactly one replaced and one replacement of the same kind; a replacement that is not a standard skill or a tool; a replaced skill that is neither standard nor a duplicate; a replaced tool that is not a tool | `Unknown proficiency.` |
| `background.replacements[<i>]` | The replaced one is not a duplicate, or an earlier row already replaced it | `This proficiency isn't a duplicate.` |
| `background.replacements[<i>]` | The replacement is already held: another source below, a fixed grant of the background, or an earlier row's replacement | `You already have this proficiency.` |
| `background.equipment` | `equipmentItemIds` does not have one entry per equipment row | `Not an allowed item.` |
| `background.equipment[<i>]` | The entry is not `null` and not among that row's items | `Not an allowed item.` |

Replacements wait for a draft without `CLASS` or `SPECIES` errors; one error per
row, the first failing rule above. **A duplicate** is a skill or tool granted by
a fixed proficiency effect of a background part (not one of its choices) that is
also granted by the draft's class, subclass, species or feats (`feats: null`: the
stored feats, `picks: null`: the stored picks), by a fixed effect or a pick of
those. A skill counts at Full or Expertise; a pick of an Expertise choice that
requires proficiency does not. Stored PDF proficiencies and the background's own
choice picks never count, and languages are never duplicates.

Equipment is checked only on the Finish that grants items: the background
changes, on a character that was not imported. A `null` entry (none chosen) never
blocks. A fixed row's entry is `null` or the row's own item; anything else,
for a fixed or a choice row, is `Not an allowed item.`

### Feat validation (create and update, B2b)

Runs only when `feats` is sent, and only when the draft has no `CLASS` or
`SPECIES` errors. `tab` is `FEATS`; `field` is `feats[<index>]` for the feat
and `feats[<index>].picks[<selectionFeatureId>]` for its own picks. One error
per feat entry (the first failing rule below), then one per choice of its
picks. The open FEAT choices come from the draft's classes, species and
`picks` (with `picks: null`, from the stored picks).

| Order | Rule | Message |
|---|---|---|
| 1 | The feat is not visible in the campaign, a row `id` that is not one of the character's rows, or a `featId` of `null` on anything but a kept PDF row without a catalogue feat | `Unknown feat.` |
| 2 | `choiceFeatureId` is not an open FEAT choice of the draft | `This choice isn't available.` |
| 3 | A second feat on the same choice | `This choice already has a feat.` |
| 4 | A non-repeatable feat twice (only a feat new in this save is rejected) | `This feat can only be taken once.` |
| 5 | A native character's feat without a choice | `Attach this feat to a choice.` |
| 6 | A feat new in this save whose prerequisites the character does not meet (checked after the draft is applied, see 5b) | `You don't meet this feat's prerequisites.` |
| picks | A feat's own picks: the pick-validation messages above (`Pick at most N.`, `Unknown option.`, `Unknown proficiency.`, `Unknown ability.`, `Unknown spell.`, `Not an allowed pick.`, `This is already picked.`, `This option is already picked.`, `This choice isn't available.`). Since B3a a feat's spell choices and a spellcasting-ability choice with several allowed abilities are picked like the others; a spellcasting-ability choice with one allowed ability is still `This choice isn't available.` | |

Too few picks on a feat, an empty feat choice and a stored feat whose
prerequisites are no longer met never block a save.

### Spell validation (create and update, B3b)

Runs per class entry that sends `spellIds`, and only when the draft has no
`CLASS` errors (it does not wait for the species); these errors come last in
`fieldErrors`. `tab` is `SPELLS`; `field` is
`classes[<index>].spells[<spellId>]` for one spell and
`classes[<index>].spells` for the entry's list as a whole.

**Block new, keep existing.** Only a spell that is **new** to the entry is
checked. A spell among the entry's stored chosen spells (5c
`classes[].spellIds`; matched by the class id, so none on create and none
after the entry's class was changed) is never rejected, whatever rule it
breaks now -- off the list, too high a level, also chosen through another
class.

One error per new spell, the first failing rule:

| Order | Rule | Message |
|---|---|---|
| 1 | A spell id the campaign cannot see (unknown, or another campaign's homebrew) | `Unknown spell.` |
| 2 | Listed more than once in the entry | `This is already chosen.` |
| 3 | Already chosen elsewhere: in another entry's `spellIds`; among the stored chosen spells of another entry of the draft that sends no `spellIds` (they stay); or a stored switched-on spell row on an unlinked class entry (named after that entry) or without any class entry (5c `spellsChosenElsewhere`). The stored spells of a class the draft drops do not count. | `Already chosen through <class name>.` / `Already chosen without a class.` (only a row without a class entry) |
| 4 | Not on the entry's spell list in the campaign: the list of the class its casting subclass names (`spellListClassId`, e.g. Wizard for Eldritch Knight), else of its class -- the seeded standard list (also through a homebrew class that replaces the standard one) plus the campaign's DM spell lists | `Not on the <class name> spell list.` |
| 5 | A spell of level 1+ above the highest spell level the entry casts at its own class level, as if single-classed (the catalogue's `maxSpellLevel`) | `<Class name> can't cast level <n> spells yet.` |
| 5 | A cantrip on an entry whose cantrip number at its level is a known 0. An unknown number (a casting class without budget rows; `cantrips: null` in the catalogue) does not block a cantrip. | `<Class name> has no cantrips.` |

In rule 4 `<class name>` is the class whose list applies: for a fighter with
a casting subclass that names the Wizard list the message is `Not on the
Wizard spell list.`. In rule 5 it is the entry's own class (`Fighter can't
cast level 2 spells yet.`, `Fighter has no cantrips.`), and in rule 3 the
class of the entry the spell is chosen through.

An entry that does not cast at its level -- no cantrip number above 0 and no
castable spell level -- and has no stored chosen spells must not carry
spells: a non-empty `spellIds` there is one error on `classes[<index>].spells`,
`This class can't choose spells.` (`[]` is fine).

**The number (rule 6), after the draft is applied.** Rules 1 to 5 run on the
draft. The number of cantrips and of spells an entry may have depends on the
saved character (a prepared caster's is its spellcasting ability modifier +
level, with the derived score -- a raise in the same draft counts -- and the
ability of the entry's imported spellcasting row when it has one), so it is
checked after the draft is applied, after the feat prerequisites, and only
when those pass. Cantrips and spells of level 1+ are counted separately, each
against the entry's number at its level (the catalogue's `spellLimits`; an
unknown number is no limit):

| Rule | Message |
|---|---|
| The list holds more cantrips than the entry's number **and at least one of them is new** to the entry | `Too many cantrips: <chosen> of <max>.` |
| The list holds more spells of level 1+ than the entry's number **and at least one of them is new** to the entry | `Too many spells: <chosen> of <max>.` |

`field` is `classes[<index>].spells`, `tab` is `SPELLS`; an entry can get
both. Being over the number through stored spells alone never fails -- the
same list, or a shorter one, is always saved. On failure the response is the
usual `400` and the whole save is rolled back, exactly like a prerequisite
failure: nothing of the draft is stored (on create, no character).

**How the lists are saved.** After the class entries are reconciled, for each
entry that sends `spellIds` the entry's **chosen rows** -- `character_spells`
rows linked to that class entry with `prepared = true` -- follow the list:

- a listed spell without a row of this entry gets one (`known` and `prepared`
  true, linked to the entry, `lastModifiedBy` the saving user);
- a listed spell with a switched-off row of this entry (`prepared = false`)
  is switched on -- the same row, stamped with the saving user;
- a chosen row of this entry that the list does not name is deleted;
- a listed spell that already has a chosen row keeps it untouched (same id,
  same change trail).

Never touched: the rows of an entry that sends no `spellIds`, rows without a
class entry, rows of unlinked class entries, and switched-off rows the list
does not name. Removing a class removes its rows as before; putting another
class in an entry's place is removing the one and adding the other, so the
new class starts without spells and every spell sent for it is new. A stored
character with two entries of the same class keeps the first: a listed spell
that was stored on the other moves to the one that stays.

### 5e. Delete an import adjustment

```
DELETE /api/{campaignId}/characters/{characterId}/adjustments/{kind}/{modificationId}?userId={userId}
```

Removes exactly one "Imported adjustment" row (`kind` as in 5c). Same access
rule as 5c.

- `200` — the updated editor payload (5c shape).
- `400 {"message":"kind must be one of VALUE, SAVE, SKILL, SPEED, SENSE"}`.
- `404` — unknown campaign/character, or the id is not an adjustment of this
  character under that kind (a player's own manual row is never deleted here).

## 6. Picked spells on the spellbook and their use counters (B3a)

### 6a. `granted` rows of the spellbook

`GET /api/{campaignId}/characters/{characterId}/spellbook?userId={userId}` returns `granted`:
the spells a character has without preparing them. Since B3a it holds two
kinds of rows, sorted by spell name:

- a **SpellEffect row** (a feature's or an attuned item's passive), keyed by
  `spellEffectId` (plus `characterFeatId` for a feat's copy), as before;
- a **picked spell** -- one row per spell picked in a spell choice. Its
  `spellEffectId` is `null` and exactly one of `characterPickId` (a class,
  subclass or species choice) and `characterFeatPickId` (a feat's choice) is
  set. That id is the row's key and the owner of its use counter.

```json
{ "spellEffectId": null, "characterPickId": 91, "characterFeatPickId": null,
  "spellId": 12, "spellName": "Fire Bolt", "spellLevel": 0,
  "accessType": "PERMANENT", "atWill": false,
  "useCost": 1, "maxUses": null, "regainAt": null, "used": null,
  "featureName": "Cantrip", "featureId": 310, "sourceName": "High Elf",
  "characterFeatId": null,
  "ability": "INT", "saveDc": 13, "attackBonus": 5 }
```

Picked spells:

- A pick counts while its choice is open (reached level, class scope, and
  for a nested choice the option above it picked) and only the first
  *allowed* distinct picks of a choice count; a feat's picks count while the
  feat row is active, up to each choice's pick count. Stored picks are not
  checked against the choice's filters again.
- `featureId` is the spell choice; `featureName` is the top-level feature it
  belongs to (`Pact Boon` for the Tome's nested cantrips). `sourceName` is
  the class's, subclass's, species' or feat's name. A feat's row also
  carries `characterFeatId`.
- Availability (`spellAccess` of the choice): `ALWAYS` (or unset) and
  `AT_WILL` are `accessType: "PERMANENT"`, with `atWill: true` for
  `AT_WILL`; `LIMITED` is `accessType: "LIMITED"` with `maxUses` = the
  choice's `spellUses` **per picked spell**, `regainAt` = its
  `spellRegainAt` (`SHORT_REST` or `LONG_REST`) and `used` = that pick's
  counter (`null` = never spent). `atWill` is `false` on every SpellEffect
  row.
- Picked spells are never in `prepared` and never count against a class's
  `preparedCantrips` / `preparedSpells`.

Every granted row carries what its source casts with -- `ability`, `saveDc`
(8 + proficiency bonus + modifier) and `attackBonus` (proficiency bonus +
modifier), each `null` when the source defines none:

| Source | Ability |
|---|---|
| Class or subclass | The class entry's spellcasting, the same numbers as its block in `classes` |
| Species | The character's species spellcasting ability; all three `null` when none is set |
| Feat | The feat row's pick on its active spellcasting-ability choice; all three `null` without one |
| Item | Always `null` |

With an ability whose score is unknown, `ability` is set and the two numbers
are `null`.

### 6b. Use counters

```
PUT /api/{campaignId}/characters/{characterId}/use-state?userId={userId}
```

Body: `{ featureId?, spellEffectId?, characterPickId?, characterFeatPickId?,
characterFeatId?, used }`. Exactly one of `featureId`, `spellEffectId`,
`characterPickId` and `characterFeatPickId` names the counter's owner;
`characterFeatId` scopes a feature's or spell effect's counter to one copy
of a feat and is not read with a pick. `200 {"used": n}`; `used: 0` keeps
the counter at 0.

For a picked spell send the `characterPickId` / `characterFeatPickId` of its
granted row:

| Case | Response |
|---|---|
| None or more than one of the four owner fields | `400` `exactly one of featureId, spellEffectId, characterPickId and characterFeatPickId must be set` |
| `used` missing or negative | `400` `used must be zero or a positive integer` |
| Unknown pick | `404` |
| The pick belongs to another character | `400` `the pick does not belong to this character` |
| The pick is no spell pick, or its choice is not `LIMITED` | `400` `useState is only tracked for picks of a LIMITED spell choice` |
| `used` above the choice's `spellUses` | `400` `used must be between 0 and N` |

`POST .../rest` clears a picked spell's counter by its choice's
`spellRegainAt`: a short rest clears the `SHORT_REST` ones, a long rest
both; a dawn clears none. A counter is removed with its pick (the editor
keeps the row of a pick that stays).

## Open items for the FE worker to flag back if wrong

1. **No update/re-import semantics.** Uploading a second PDF for the same
   player creates a second, independent `Character` row. Flag if
   re-importing should instead update an existing character.
2. **No multi-character picker.** If the list endpoint above ever returns
   more than one character for a player, nothing in MUSYNC-103-106 says
   how to choose between them — flag it if that's needed now.
