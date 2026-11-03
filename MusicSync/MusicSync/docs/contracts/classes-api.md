# Classes API (Backend)

Covers the `[BE]` subtasks of epic **MUSYNC-123 "Data Model - Classes"**:
`MUSYNC-125` (data model), `MUSYNC-127` (DM-only authorization),
`MUSYNC-130` (CRUD API), and `MUSYNC-133` (Barbarian seed data) — backing
the DM-Space stories `MUSYNC-126` and `MUSYNC-129`, and the two `[FE]`
subtasks `MUSYNC-128` (DM-Space nav/landing page) and `MUSYNC-131`
(Class/Feature/Action management UI).

Also covers the `[BE]` subtasks of epic **MUSYNC-166 "Data Model -
Passives"**: `MUSYNC-167`/`MUSYNC-168` (Passive/Effect data model),
`MUSYNC-178` (DTOs), `MUSYNC-179` (CRUD API), and `MUSYNC-170` (Unarmored
Defense seed data) — backing the DM-Space story `MUSYNC-169` and its
`[FE]` subtasks `MUSYNC-181`/`MUSYNC-182`. `FeatureDTO` gaining a
`passives` array is purely additive — unlike MUSYNC-134's removals from
`Character`, nothing existing FE code already depends on breaks.

## Conventions shared with the rest of the API

- Every `/api/**` route requires the existing `Authorization: Bearer <jwt>`
  header (checked by `JwtInterceptor`); it does **not** identify the caller.
- The caller's identity is always passed explicitly as a `userId` query
  param, exactly like every other endpoint in this API.
- **Every endpoint below is DM-only** — not just the mutating ones. The
  epic's AC frames DM-Space itself as DM-restricted ("Access is restricted
  to the DM"), so even the read (`GET`) endpoints reject a non-DM caller.
  "DM" means the campaign's `owner` only, **not** co-owners — same rule as
  every other DM-gated endpoint in this API (e.g. the consent-sheet
  summary, the catalog's create endpoint).
- Error bodies are `{"message": "..."}` on 400/403/404/409 unless noted.
- `404` if `campaignId` doesn't exist, checked before the DM check.
  `403 {"message": "..."}` if the caller isn't that campaign's DM.

---

## Data shape

A `Class` (table `classes`) is either **global** — one of the 13 SRD
classes, seeded once by `GlobalClassSeeder`, `campaignId: null`, shared
read-only across every campaign — or **homebrew**: DM-authored, scoped to
one campaign (`campaignId` set), and freely editable. Both shapes are the
same entity and the same wire format (class-model-merge D1/D2) — there is
no separate "campaign class" type any more. Each is a container of
`Feature`s; each `Feature` has zero or more `Action`s; an `Action` that is
an attack (`isAttack: true`) carries up to two `Damage`s plus
targeting/timing fields. Every mutation below returns the **full,
refreshed `Class`** (the whole tree, not just the piece you changed) —
same "return the whole parent" convention as the consent-sheet save
endpoint — so re-render your whole view from the response instead of
patching state locally.

**Mutations only ever operate on a campaign's own classes — never a
global one.** Every mutating endpoint below (update, `/budgets`,
`/replaces`, delete, and every Feature/Action/Passive/Effect route) looks
the class up scoped to `campaignId`, so a global class id is a plain `404`
there, the same as an id that doesn't exist at all — never a silent
no-op and never an edit of shared SRD data. The two read endpoints
(1 and 2) and `/copy` (which by design only accepts a global class id) are
the exceptions.

Rules data — `casterProgression`, `hitDie`, `mainAbilities` — lives on the
class itself now (class-model-merge): on a global class it comes from the
SRD seed; on a homebrew class the DM sets it via endpoint 4.
`casterProgression` is `null` until a DM (or a seeder) explicitly sets it
— `null` means "never decided," not "does not cast"; `CasterProgressionResolver`,
not this API, is what treats `null` as `NONE` for calculation purposes. A
homebrew class also carries `replacesClassId` — the global class it
stands in for (D8). Every class carries `budgets`, its per-level spell
budget rows: pre-seeded for the SRD casters on a global class (see the
global example below), DM-editable on a homebrew class via endpoint 5.

A homebrew class that replaces a global one (the seeded "Barbarian
(Homebrew)" — see Seeded reference data below):

```json
{
  "id": 21,
  "campaignId": 1,
  "name": "Barbarian (Homebrew)",
  "casterProgression": "NONE",
  "hitDie": "D12",
  "mainAbilities": ["STR"],
  "replacesClassId": 2,
  "budgets": [],
  "features": [
    {
      "id": 10,
      "level": 1,
      "name": "Rage",
      "description": "Rage",
      "maxUses": 2,
      "regainAt": "LONG_REST",
      "actions": [
        {
          "id": 100,
          "actionType": "BONUS_ACTION",
          "isAttack": false,
          "name": "Rage",
          "description": "Rage",
          "parentActionId": null,
          "mainAbility": null,
          "range": null,
          "durationAmount": null,
          "durationUnit": null,
          "damages": []
        }
      ],
      "passives": []
    },
    {
      "id": 11,
      "level": 1,
      "name": "Unarmored Defense",
      "description": "Unarmored Defense",
      "maxUses": null,
      "regainAt": null,
      "actions": [],
      "passives": [
        {
          "id": 50,
          "name": "Unarmored Defense",
          "description": "AC = 10 + DEX modifier + CON modifier while not wearing armor.",
          "effects": [
            {
              "id": 200,
              "effectType": "MODIFICATION",
              "targetType": "ADJUSTABLE_VALUE",
              "adjustableValue": "ARMOR_CLASS",
              "skillDefinitionId": null,
              "savingThrowAbility": null,
              "speedType": null,
              "senseType": null,
              "type": "SET_BASE",
              "valueSource": "FLAT",
              "flatValue": 10,
              "sourceAbility": null,
              "label": "Unarmored Defense"
            },
            {
              "id": 201,
              "effectType": "MODIFICATION",
              "targetType": "ADJUSTABLE_VALUE",
              "adjustableValue": "ARMOR_CLASS",
              "skillDefinitionId": null,
              "savingThrowAbility": null,
              "speedType": null,
              "senseType": null,
              "type": "BONUS",
              "valueSource": "ABILITY_MODIFIER",
              "flatValue": null,
              "sourceAbility": "DEX",
              "label": "Unarmored Defense (DEX)"
            },
            {
              "id": 202,
              "effectType": "MODIFICATION",
              "targetType": "ADJUSTABLE_VALUE",
              "adjustableValue": "ARMOR_CLASS",
              "skillDefinitionId": null,
              "savingThrowAbility": null,
              "speedType": null,
              "senseType": null,
              "type": "BONUS",
              "valueSource": "ABILITY_MODIFIER",
              "flatValue": null,
              "sourceAbility": "CON",
              "label": "Unarmored Defense (CON)"
            }
          ]
        }
      ]
    }
  ]
}
```

A global class looks the same, just with `campaignId: null` and no
`replacesClassId` (global classes never replace anything). The nine SRD
classes with Spellcasting or Pact Magic also come with `budgets`
pre-seeded for levels 1-20 by `ClassSpellBudgetSeeder` (not through this
API — endpoint 5 only ever targets a homebrew class); a prepared caster
like Wizard seeds `cantripsKnown` but leaves `spellsKnown: null`
(`SpellBudgetCalculator` computes a prepared caster's count instead of
reading it from here — see `docs/contracts/character-sheet-calculated-values-api.md`);
Barbarian, Fighter, Monk, and Rogue get no budget rows at all:

```json
{
  "id": 13,
  "campaignId": null,
  "name": "Wizard",
  "casterProgression": "FULL",
  "hitDie": "D6",
  "mainAbilities": ["INT"],
  "replacesClassId": null,
  "budgets": [
    { "classLevel": 1, "cantripsKnown": 3, "spellsKnown": null }
  ],
  "features": []
}
```

An attack Action looks like this (`Damage` amounts are dice counts, not
totals — `{"die":"D12","amount":1,...}` means "roll 1d12"):

```json
{
  "id": 101,
  "actionType": "ACTION",
  "isAttack": true,
  "name": "Greataxe Swing",
  "description": "Greataxe Swing",
  "parentActionId": null,
  "mainAbility": "STR",
  "range": 5,
  "durationAmount": 1,
  "durationUnit": "ROUNDS",
  "damages": [
    { "id": 200, "die": "D12", "amount": 1, "baseDamage": null, "damageType": "SLASHING" }
  ]
}
```

**`isAttack` is spelled exactly that on the wire**, both in responses and
in every request body below — pinned there deliberately (the underlying
Java field is named differently internally; this is invisible to you and
just means "trust the field name below, it won't ever come back as
`attack`").

### Enums

- `ActionType`: `ACTION`, `BONUS_ACTION`, `REACTION`, `FREE_ACTION`
- `RegainAt`: `LONG_REST`, `SHORT_REST`, `DAWN`, `NEVER`
- `TimeUnit` (Duration unit): `SECONDS`, `MINUTES`, `HOURS`, `DAYS`, `ROUNDS`
- `Die` (Damage die): `NONE`, `D4`, `D6`, `D8`, `D10`, `D12`, `D20`
- `MainAbility`: `STR`, `DEX`, `CON`, `INT`, `WIS`, `CHA`
- `DamageType`: `ACID`, `BLUDGEONING`, `COLD`, `FIRE`, `FORCE`, `LIGHTNING`,
  `NECROTIC`, `PIERCING`, `POISON`, `PSYCHIC`, `RADIANT`, `SLASHING`,
  `THUNDER`
- `EffectType` (wire discriminator for the `effects` array): `MODIFICATION`, `CONDITION`, `SPELL`, `PROFICIENCY`
- `ModificationTargetType`: `ADJUSTABLE_VALUE`, `SKILL`, `SAVING_THROW`, `SPEED`, `SENSE`
- `AdjustableValue` (required on every `ModificationEffect` with
  `targetType: "ADJUSTABLE_VALUE"`): `STRENGTH`, `DEXTERITY`,
  `CONSTITUTION`, `INTELLIGENCE`, `WISDOM`, `CHARISMA`, `ARMOR_CLASS`,
  `INITIATIVE`, `PROFICIENCY_BONUS`, `MAX_HP`, `PASSIVE_PERCEPTION`,
  `PASSIVE_INSIGHT`, `PASSIVE_INVESTIGATION`. A `PROFICIENCY_BONUS`
  modification can't use `valueSource: "PROFICIENCY_BONUS"` (400).
- `ValueSource`: `FLAT`, `ABILITY_MODIFIER`, `PROFICIENCY_BONUS`, `LEVEL`
  (`LEVEL` = the granting class entry's level for class/subclass features,
  the total level for species and feat features; `flatValue` and
  `sourceAbility` must be omitted)
- `ConditionEffectMode`: `APPLY`, `IMMUNE`, `ADVANTAGE_AGAINST`
- `Conditions` (required on every `ConditionEffect`): `BLINDED`,
  `CHARMED`, `DEAFENED`, `EXHAUSTION`, `FRIGHTENED`, `GRAPPLED`,
  `INCAPACITATED`, `INVISIBLE`, `PARALYZED`, `PETRIFIED`, `POISONED`,
  `PRONE`, `RESTRAINED`, `STUNNED`, `UNCONSCIOUS`
- `SpeedType` (required on a `ModificationEffect` with `targetType:
  "SPEED"`): `WALKING`, `SWIMMING`, `CLIMBING`, `FLYING`, `BURROWING`
- `SenseType` (required on a `ModificationEffect` with `targetType:
  "SENSE"`): `DARKVISION`, `BLINDSIGHT`, `TREMORSENSE`, `TRUESIGHT`
- `SpellAccessType`: `PERMANENT`, `LIMITED`
- `ModificationType` (reused from the Modifications epic): `BONUS`, `SET_BASE`, `OVERRIDE`

`savingThrowAbility` and `sourceAbility` on a `ModificationEffect` both
use the same `Ability` enum listed above as `MainAbility` (`STR`, `DEX`,
`CON`, `INT`, `WIS`, `CHA`) — one value set, two field names depending on
context.

### Field rules the FE forms need to enforce (also enforced server-side)

- A `Feature`'s `name` and an `Action`'s `name` are **required on create
  and edit** — missing or blank is a `400` (`name is required`). Both are
  trimmed server-side before saving (send whatever you have; don't rely on
  your own trim, and don't expect the stored/returned value to be
  re-trimmed on a later read). The column allows at most 120 characters,
  and this is enforced on the trimmed value before saving — sending a
  longer name is a clean `400` (`name must be at most 120 characters`),
  not a database error. The one exception is the `name` a WEAPON item
  generates for its weapon attack Action (see `items-inventory-api.md`
  section 3.7): that path is exempt from this validation by design and
  instead silently truncates to 120 characters.
- A `Feature`'s `maxUses` and `regainAt` are **both-or-neither** — set
  neither for a purely passive feature (e.g. Unarmored Defense), or set
  both together for a limited-use one (e.g. Rage). Sending only one of the
  two is a `400`.
- An `Action` with `isAttack: false` must **omit** `mainAbility`, `range`,
  `durationAmount`, `durationUnit`, and `damages` (send them `null`/absent,
  not empty-but-present-with-zeros) — sending any of them is a `400`.
- An `Action` with `isAttack: true` **requires** `mainAbility`, `range`,
  `durationAmount`, and `durationUnit`, and allows 0-2 entries in
  `damages` (not required to be non-empty — a pure to-hit action with no
  damage dice is valid).
- `parentActionId` (optional, for Parent/Sub-Actions like Channel Divinity
  → Turn Undead): the referenced Action must belong to the **same
  Feature**, must itself have no parent (max 1 level deep — you can't
  nest three levels), and must not itself be `isAttack: true` (a Sub-Action's
  parent is always a pure container). Violating any of these is a `400`;
  a `parentActionId` that doesn't exist at all is a `404`. Marking an
  Action `isAttack: true` while it currently has its own Sub-Actions is
  also a `400` — a container can't retroactively become a leaf attack.
- Every Effect object carries an `effectType` field that says which of the
  four shapes it is — this is how the FE (and Jackson) tell
  `ModificationEffect`/`ConditionEffect`/`SpellEffect`/`ProficiencyEffect` apart in the mixed
  `effects` array. Always send it; it's required on every create/edit body
  too.
- A `ModificationEffect` has exactly one of `adjustableValue`,
  `skillDefinitionId`, `savingThrowAbility`, `speedType`, `senseType` set,
  and it must be the one matching `targetType` (e.g. `targetType:
  "SAVING_THROW"` requires `savingThrowAbility` set and the other four
  omitted). Violating this is a `400`. When `targetType: "SKILL"`, pick
  `skillDefinitionId` from `GET /api/skill-definitions` (see
  `character-sheet-api.md`) — not a hardcoded list; there is no
  campaign-scoped skill endpoint, skills are global reference data.
- A `ModificationEffect` with `valueSource: "FLAT"` requires `flatValue`
  and omits `sourceAbility`; `valueSource: "ABILITY_MODIFIER"` requires
  `sourceAbility` and omits `flatValue`; `valueSource:
  "PROFICIENCY_BONUS"` omits both. `label` is always required.
- A `SpellEffect` with `accessType: "LIMITED"` requires `maxUses` and
  `regainAt`; `accessType: "PERMANENT"` omits both.
- A `SpellEffect`'s `spellId` must reference a global spell (no owning
  campaign) or a homebrew spell belonging to this same campaign — same
  rule as `PUT /spelllists/{listId}/spells` (see `spells-api.md`).
  Violating this is a `400`.
- A `ProficiencyEffect` (derived-sheet-values D10) grants a proficiency
  to whoever holds the feature. `category` is required
  (`ARMOR`/`WEAPON`/`TOOL`/`SKILL`/`LANGUAGE`). For `ARMOR`/`WEAPON`/
  `TOOL`/`LANGUAGE`, `value` is the constant name of that category's enum
  and `skillDefinitionId`/`level` are omitted; for `SKILL`, send
  `skillDefinitionId` (and no `value`) plus an optional `level`
  (`FULL` default, or `EXPERTISE`). `firstClassOnly` (optional boolean,
  default false; omitted on edit = unchanged) marks a grant that applies
  only when the owning class is the character's first class. Proficiency
  effects exist only on feature passives (classes, subclasses, species,
  feats) — never on item passives. On edit, an omitted (`null`) `level` keeps the stored level while the grant stays a `SKILL` grant; it defaults to `FULL` only on create or when an edit changes the category to `SKILL`. The `400` messages:

  | Case | Message |
  |---|---|
  | `category` missing | `category is required` |
  | unknown `value` | `value must be a <CATEGORY> constant` |
  | `value` on a SKILL grant | `a SKILL grant takes skillDefinitionId, not value` |
  | SKILL grant without id | `skillDefinitionId is required for a SKILL grant` |
  | unknown skill id | `skillDefinitionId does not exist` |
  | `level` other than FULL/EXPERTISE | `level must be FULL or EXPERTISE` |
  | `level` on a non-SKILL grant | `level is only allowed on a SKILL grant` |
  | `skillDefinitionId` on a non-SKILL grant | `skillDefinitionId is only allowed on a SKILL grant` |
  | `firstClassOnly: true` off a class | `firstClassOnly is only allowed on class features` |
  | item passive | `proficiency effects are only allowed on feature passives` |

---

## 1. List a campaign's classes

```
GET /api/{campaignId}/classes?userId={dmId}
```

`200 OK` with an array of the full shape above — **every global class
first, then this campaign's own homebrew classes** (each entry's
`features` fully populated, same as endpoint 2) — not paginated, not a
summary. Given the expected number of homebrew classes per campaign, this
returns everything in one call; flag it if a campaign ever needs enough
classes that this becomes a problem.

## 2. Get one class

```
GET /api/{campaignId}/classes/{classId}?userId={dmId}
```

`200 OK` with the full shape above — `classId` may be a global class or
one of this campaign's own (reads are not campaign-scoped the way
mutations are). `404` if `classId` doesn't exist, or is a homebrew class
belonging to a different campaign (never a cross-campaign leak).

## 3. Create a class

```
POST /api/{campaignId}/classes?userId={dmId}
body: { "name": "Berserker" }
```

Always creates a homebrew class in this campaign (`hitDie`,
`mainAbilities`, `casterProgression` all unset — use endpoint 4 to set
them after creating). There's no way to set rules fields on create itself.

- `201 Created`: the new class (empty `features: []`, `budgets: []`).
- `400 {"message": "name is required"}` if `name` is missing/blank.
- `400` if `name` (case-insensitive, trimmed) is the name of a global
  (SRD) class — a homebrew class may never reuse one (D1) — with a
  ready-to-use suggestion:
  `{"message": "'Cleric' is the name of an SRD class. Pick another name, e.g. 'Cleric (Homebrew)'."}`
  (`'Cleric (Homebrew 2)'`, etc. if that's also taken).
- `409 {"message": "a class named '...' already exists in this campaign"}`
  if a **homebrew** class with that name (case-insensitive) already exists
  in this campaign — the global-name check above runs first, so this only
  fires for a same-campaign homebrew duplicate.
- **Back-links matching character class entries (BE-3).** Any character
  class entry in this campaign that has no class linked yet (`Class.
  linkedClass` — exposed as `classes[].classId` on the character sheet,
  see `character-sheet-api.md`) whose parsed name matches this new
  class's name, case-insensitively, is linked to it now. This only
  repairs characters imported *before* the class existed — re-uploading a
  PDF is not a recovery path (see `character-sheet-api.md` open item 1).

## 4. Update a class

```
PUT /api/{campaignId}/classes/{classId}?userId={dmId}
body: { "name": "Berserker", "casterProgression": "NONE", "hitDie": "D12", "mainAbilities": ["STR"] }
```

Named "update", not "rename": besides `name`, this is also how a DM sets
a homebrew class's rules fields (class-model-merge). `name` is required
on every call; the other fields are independently optional and use
**partial-update ("null/absent = unchanged") semantics** — send only what
you're changing:

- `casterProgression` (nullable enum): `null`/absent leaves it unchanged.
  There's no way to reset it back to `null` through this endpoint once
  it's been set — send `"NONE"` for "does not cast," not `null`.
- `hitDie` (nullable enum): same "null/absent = unchanged" rule.
- `mainAbilities` (nullable list of `Ability`): `null`/absent leaves it
  unchanged, but an **explicit `[]` clears it** — full-replace when
  present, since (unlike `casterProgression`) there's no "unset" state
  worth protecting here. `400 {"message": "mainAbilities must not repeat
  or contain null"}` if the list has a duplicate or a `null` entry.
- `savingThrowProficiencies` (nullable list of `Ability`): `null`/absent
  leaves it unchanged; an **explicit `[]` clears it**. At most two
  abilities: `400 {"message": "savingThrowProficiencies must hold at most
  two abilities"}`; `400 {"message": "savingThrowProficiencies must not
  repeat or contain null"}` on a duplicate or `null` entry. Validated
  before anything is mutated, so a rejected list leaves the class as it
  was. The sheet derives a character's saving-throw proficiencies from
  their first class's list.
- `spellcastingAbility` (nullable `Ability`): `null`/absent leaves it
  unchanged (no way to reset to `null`). The ability this class's spell
  save DC and attack bonus use.

Both fields are returned on every class DTO: `savingThrowProficiencies`
(never `null`, `[]` when unset) and `spellcastingAbility` (`null` for a
non-caster). The 13 global classes are seeded with their PHB (plus
Artificer, TCE) values on every boot.

**Subclass `spellcastingAbility`.** The subclass DTO and the subclass
POST/PUT body carry `spellcastingAbility` (nullable `Ability`), the casting
ability of a subclass that grants its own spellcasting (Eldritch Knight,
Arcane Trickster). On PUT, `null`/absent leaves it unchanged.
`DELETE .../subclasses/{id}/caster-progression` clears it together with
`casterProgression`.

**Subclass `spellListClassId`.** The subclass DTO and the subclass POST/PUT
body carry `spellListClassId` (nullable `Long`, V41): the class whose spell
list a casting subclass uses (Eldritch Knight: Wizard). `null` means the
parent class's own list. It must name a global class or a class of the
campaign (`400 {"message":"Unknown class."}`) and is only valid when the
subclass's progression (the body's, else the stored one on PUT) is not
`null`/`NONE` (`400 {"message":"Only a casting subclass can name a spell
list."}`). On PUT, `null`/absent leaves it unchanged; the PUT body's
`clearSpellListClass` (boolean, `false` when absent, ignored on POST) clears
it and keeps the progression and ability (sent together with a non-null
`spellListClassId`: `400 {"message":"Send either spellListClassId or
clearSpellListClass, not both."}`). A PUT whose effective progression is
`NONE` clears a stored list as well. `DELETE .../subclasses/{id}/caster-progression` clears it together with
`casterProgression`. Deleting a class a subclass names is
`409 {"message":"a subclass uses this class's spell list; change that subclass first"}`.
The spellbook's available spells for an entry linked to such a subclass come
from this class's list.

Only a homebrew class can be targeted (see the Data shape note above) —
these fields aren't editable on a global class through any endpoint.

- `200 OK`: the refreshed class.
- `400`/`409`/`404` on `name` — same rules as create (the `409` check
  excludes the class's own current name, so renaming to the same name is
  a no-op, not a conflict). `404` if `classId` isn't a class of this
  campaign (including a global class id — see the Data shape note above).
- **Does not re-run the back-link repair (BE-3).** Unlike create, this
  never links or unlinks character class entries — even entries that
  would now match the new name, or would no longer match the old one.
  This is deliberate: releasing entries that no longer match would
  silently strip a character's Features once BE-4 materialises them.

## 5. Set a class's spell budgets

```
PUT /api/{campaignId}/classes/{classId}/budgets?userId={dmId}
body: { "rows": [{ "classLevel": 1, "cantripsKnown": 3, "spellsKnown": 6 }] }
```

Full-replace, not a merge — every existing budget row for this class is
deleted and re-inserted from `rows` in one call. Only a homebrew class can
be targeted (see the Data shape note above).

- `200 OK`: the refreshed class, `budgets` sorted by `classLevel`
  ascending.
- `404` if `classId` isn't a class of this campaign.
- `400 {"message": "rows is required"}` if the body or `rows` is missing.
- `400 {"message": "each row needs a unique classLevel from 1 to 20"}` if
  any row's `classLevel` is missing, out of `1..20`, or repeats another
  row's.
- `400 {"message": "counts must be 0 or more"}` if `cantripsKnown` or
  `spellsKnown` is negative (both are optional — omit either for a class
  level that grants none of that kind).

## 6. Set the class a homebrew class replaces

```
PUT /api/{campaignId}/classes/{classId}/replaces?userId={dmId}
body: { "replacesClassId": 1 }
```

D8: which global class this homebrew class stands in for — the PDF
importer resolves that global's name to this homebrew class instead (see
`character-sheet-api.md`'s D8 resolution order). `replacesClassId: null`
clears the link, a real reachable state (a fully custom class), unlike
`UpdateClassRequestDTO`'s fields where `null` means "leave unchanged."
Only a homebrew class can be targeted.

- `200 OK`: the refreshed class.
- `404` if `classId` isn't a class of this campaign.
- `400 {"message": "replacesClassId must be a global class"}` if
  `replacesClassId` is set but doesn't resolve to a global class.
- `400 {"message": "'<other class name>' already replaces <global name>
  in this campaign"}` if another class in this campaign already replaces
  that same global class — V28's unique index allows only one
  replacement per global class per campaign.

## 7. Copy a global class into the campaign

```
POST /api/{campaignId}/classes/{classId}/copy?userId={dmId}
body: { "name": "My Cleric" }
```

Deep-copies a global class's entire feature tree (Features, Actions,
Damages, Passives, Effects) and its spell budgets into this campaign as a
new homebrew class (class-model-merge Task 6) — everything the DM would
otherwise have to recreate by hand. `classId` must be a **global** class;
this is the one endpoint that takes a global class id as its subject.

The body is optional (a request with no body, or `{}`, is fine). Without
a usable `name`, the copy is named `"<Global name> (Homebrew)"`
(`"(Homebrew 2)"`, etc. if that collides) — the same suggestion algorithm
as the create-name-collision `400` above. If no other class in this
campaign already replaces the source global class, the copy is set to
replace it (`replacesClassId` on the response points back at the
source) — same as endpoint 6, but automatic here.

- `201 Created`: the new homebrew class, full tree and budgets included.
- `404` if `classId` doesn't exist at all.
- `400 {"message": "only global classes can be copied"}` if `classId`
  exists but is a homebrew class (this campaign's or another's).
- `400`/`409` naming rules — same as create — apply to the resolved name,
  whether it came from the request body or the auto-generated suggestion.

## 8. Delete a class

```
DELETE /api/{campaignId}/classes/{classId}?userId={dmId}
```

`200 OK` with no body. Deletes every Feature/Action/Damage beneath it —
this is a hard, cascading delete with no confirmation step server-side;
put one in the UI. Only a homebrew class can be targeted.

`404` if `classId` isn't a class of this campaign.

`409 {"message": "this class is still referenced by one or more spell
lists; remove it from those lists first"}` if the class is still attached
to one or more SpellLists (see `spells-api.md`). The cascade deliberately
stops at the module boundary: the DM has to detach the class from those
lists first rather than have them edited silently.

**A class still assigned to a character's class entry can't be deleted
either (D6) — this is now a `409`, not a silent unlink.** Unlike the
pre-merge behaviour, deleting a class no longer clears the link on the
character's side:

`409 {"message": "1 character class entry uses this class; assign them to
another class first"}` (or `"N character class entries use this class;
..."` for `N > 1`) if `characterClassEntryRepository.countByLinkedClass_Id`
finds any character class entry (`classes[].classId` on the character
sheet) still pointing at this class. The DM has to reassign those entries
first — via `PUT /{campaignId}/class-entries/{entryId}` below — and retry.

**The class's spell budget rows are deleted with the class.** `class_spell_budgets`
has no `ON DELETE CASCADE` for this table, so the budget rows are deleted
explicitly before the class row, inside the same transaction as the class
delete itself.

---

## Class-entry assignment endpoints (DM Space)

Separate `ClassEntryController`, not `ClassController`: these operate on
`character_classes` rows (one of a character's class *entries*, e.g. "the
Cleric entry on Gordon Tumbleweed's sheet"), not on `Class` rows
themselves. Added so the DM can (re)point a character's class entry at a
class — global or this campaign's own homebrew — from DM Space, without
touching the character sheet page, which is the player's own view
(class-model-merge Task 5). Same DM-only auth as every other endpoint on
this page.

### List a campaign's class entries

```
GET /api/{campaignId}/class-entries?userId={dmId}
```

`200 OK` with one row per class entry across every character in this
campaign, ordered by `entryId` ascending:

```json
[
  { "entryId": 4, "characterId": 1, "characterName": "Gordon Tumbleweed", "entryName": "Cleric", "level": 5, "classId": 2, "className": "Cleric (Homebrew)" }
]
```

`ClassEntryDTO`. `entryName` is the class name exactly as parsed from the
PDF (`Class.name`); `className` is the same display resolution as
`Class.displayName()` — the linked class's name if `classId` is set,
otherwise `entryName` again — so the DM sees exactly what the player's
sheet shows, not just the raw linkage state. `classId`/`className` are
`null`/`entryName` respectively when nothing is linked yet.

`404` if `campaignId` doesn't exist. `403 {"message": "only the
campaign's DM can access DM-Space"}` if the caller isn't that campaign's
DM.

### Assign a class entry to a class

```
PUT /api/{campaignId}/class-entries/{entryId}?userId={dmId}
body: { "classId": 2 }
```

Points this class entry's link at `classId` — global or this campaign's
own homebrew. The entry itself (and its id) is unchanged, so anything
keyed to the entry (`character_spells.character_class_id`, prepared-caster
counters) stays attached.

- `200 OK`: the refreshed row, same shape as the list above.
- `404` if `campaignId` doesn't exist, or `entryId` doesn't exist as a
  class entry belonging to a character in this campaign (cross-campaign
  entries never match).
- `403` same DM-only rule as the list endpoint.
- `400 {"message": "classId is required"}` if the body or `classId` is
  missing.
- `400 {"message": "classId must be a global class or a class of this
  campaign"}` if `classId` doesn't resolve to a global class or a
  homebrew class of this campaign.

## 9. Add / edit / remove a Feature

```
POST   /api/{campaignId}/classes/{classId}/features?userId={dmId}
PUT    /api/{campaignId}/classes/{classId}/features/{featureId}?userId={dmId}
DELETE /api/{campaignId}/classes/{classId}/features/{featureId}?userId={dmId}
```

Body (POST and PUT, same shape):

```json
{ "level": 1, "name": "Rage", "description": "Rage", "maxUses": 2, "regainAt": "LONG_REST" }
```

- `201 Created` (POST) / `200 OK` (PUT, DELETE): the class's **full
  refreshed tree**, same shape as endpoint 2.
- `400` on the field rules above. `404` if the class or (for PUT/DELETE)
  the feature doesn't exist under it.
- Deleting a Feature deletes every Action/Damage beneath it.
- On a homebrew **class**, **subclass** (`subclasses/{subclassId}/features`),
  **species** (`species/{speciesId}/features`) or background (§13), DELETE of
  a feature is refused while a character has picked it or anything below it
  (its options, choices nested under them, their options):
  `409 a character has picked 'X' or something inside it; it can't be
  deleted`. It is also refused while a character's feat fills it or a FEAT
  choice below it: `409 a character took a feat for 'X' or a choice inside
  it; it can't be deleted`. A PUT of a CHOICE that would strand a pick is
  refused, checked in this order (a FEAT choice's attached feats count as
  its picks):
  - raising `level` above a picking character's level basis: `409 a level N
    character picked 'X'; it can't move above level N` (top-level choices
    only: a choice nested under an option is reached through it, so only its
    `pickCounts` rows are checked);
  - `pickCounts` allowing fewer picks than a character made, at the row in
    effect at its level basis: `409 a character made N picks for 'X'; it
    can't allow fewer`;
  - PROFICIENCY: a picked value or skill outside the new category or allowed
    list: `409 a character picked 'V' for 'X'; keep it in the allowed list`;
  - ABILITY: a picked ability off `abilities`: `409 a character picked STR
    for 'X'; keep it in the allowed abilities`, or `allowRepeat` turned off
    while a character picked one twice: `409 a character picked STR twice for
    'X'; allowRepeat must stay on`;
  - SPELLS: a picked spell the new `ritualOnly`, `attackRollOnly`,
    `spellLevel` or `spellClassId` excludes: `409 a character picked 'S' for
    'X'; the new spell filter would exclude it`.

  The level basis is the character's class entry level for a class or
  subclass choice and its total level for a species one. A background's
  choices have no level basis (one row, every part at level 1), nor does a
  pick whose class entry is gone: the largest row counts and the level is not
  checked. A request the tree rejects anyway (a type change, bad Selection
  fields, a `spellClassId` that is not a global class or one of this
  campaign) gets the tree's 400, not a 409. Global (SRD) trees are read-only
  (404).

### Proficiency choices (`kind: "CHOICE"`, `selectionType: "PROFICIENCY"`)

A Proficiency Selection (`proficiencyCategory` ARMOR, WEAPON, TOOL, SKILL or
LANGUAGE) takes five more body fields, and the feature response carries the
same five. Like every other Selection field, **a create/update body replaces
all of them: an absent field is cleared** (level `null`, scope `null`, flag
`false`, list empty), so an update must resend what it keeps.

| Request field | Response field | Meaning |
|---|---|---|
| `allowedValues: string[]` | `allowedValues: string[]` | The constants the character may pick from (the category's enum names, e.g. `"LUTE"`). Not used on a Skill Selection. Empty = any constant of the category. |
| `allowedSkillIds: number[]` | `allowedSkillIds: number[]` | The same for a Skill Selection, as skill definition ids. Empty = any skill. Listed in storage (id) order. |
| `proficiencyLevel: "FULL" \| "EXPERTISE"` | `proficiencyLevel` (raw) | The level a picked skill is granted at. `null` means `FULL`. Skill Selections only. |
| `classScope: "ANY" \| "FIRST_CLASS" \| "MULTICLASS"` | `classScope` (raw) | Whether the choice applies only to a character's first class, only to a multiclass entry, or either. `null` means `ANY`. Class features only. |
| `requiresProficiency: boolean` | `requiresProficiency: boolean` | An Expertise choice that only offers skills the character is already proficient in. Needs `proficiencyLevel: "EXPERTISE"`. |

`allowedValues` / `allowedSkillIds` are read from the response only on a
Proficiency Selection; every other feature answers empty lists, `null` level
and scope, and `requiresProficiency: false`.

`400 {"message": ...}` rules (checked after the Selection rules above, first
failure wins):

| Condition | Message |
|---|---|
| any of the five fields set on a Selection that isn't PROFICIENCY | allowedValues, allowedSkillIds, proficiencyLevel, classScope and requiresProficiency belong to a Proficiency Selection |
| `allowedValues` on a SKILL Selection | a Skill Selection's allowed list uses allowedSkillIds |
| `allowedSkillIds` on a non-SKILL Selection | allowedSkillIds belong to a Skill Selection |
| a value that isn't a constant of the category | allowedValues must be `<CATEGORY>` constants |
| an id that isn't a skill definition | unknown skill in allowedSkillIds |
| a repeated value or id | allowed values must be unique |
| `proficiencyLevel` other than FULL or EXPERTISE | proficiencyLevel must be FULL or EXPERTISE |
| `proficiencyLevel` on a non-SKILL Selection | proficiencyLevel is only allowed on a Skill Selection |
| `requiresProficiency: true` without `proficiencyLevel: "EXPERTISE"` | requiresProficiency needs proficiencyLevel EXPERTISE |
| `classScope` FIRST_CLASS or MULTICLASS on a species, subclass or feat feature (`ANY` is accepted anywhere) | classScope is only allowed on class features |
| a non-empty allowed list shorter than a `pickCounts` row's `picks` | picks can't exceed the number of allowed values |

Editing the allowed list never fails because of characters' stored picks and
never deletes any; the character editor drops picks that are no longer allowed.

#### Second category and saving-throw grant (B2b)

Two more Selection fields, replaced like the rest (absent = cleared) and
answered on the feature response (`null` / `false` when unused):

| Request field | Response field | Meaning |
|---|---|---|
| `secondProficiencyCategory: ProficiencyCategory` | `secondProficiencyCategory` (raw) | A PROFICIENCY choice whose picks may each be of `proficiencyCategory` or of this one (Skilled: skill or tool). |
| `grantsSavingThrow: boolean` | `grantsSavingThrow: boolean` | An ABILITY choice with `abilityPurpose: "SCORE_INCREASE"`: each picked ability also grants that saving-throw proficiency (Resilient). |

A two-category choice has no allowed list, grant level or class scope.

Both fields are **feat-only**: only the feat derivation
honours them, so a class, subclass or species Selection (nested ones
included) that sets either is answered 400.

| Condition | Message |
|---|---|
| `secondProficiencyCategory` on a Selection that isn't PROFICIENCY | secondProficiencyCategory belongs to a Proficiency Selection |
| `secondProficiencyCategory` on a class, subclass or species Selection | secondProficiencyCategory is only supported on feats for now |
| `secondProficiencyCategory` equal to `proficiencyCategory` | secondProficiencyCategory must differ from proficiencyCategory |
| `secondProficiencyCategory` together with `allowedValues`, `allowedSkillIds`, `proficiencyLevel`, `classScope` or `requiresProficiency: true` | a two-category Proficiency Selection has no allowed list, grant level or class scope |
| `grantsSavingThrow: true` on anything but an ABILITY Selection with purpose SCORE_INCREASE | grantsSavingThrow belongs to an Ability Selection that increases scores |
| `grantsSavingThrow: true` on a class, subclass or species Selection | grantsSavingThrow is only supported on feats for now |

The two-category rule is checked before the allowed-list rules above, so its
message wins.

#### Spell choice settings and a class on every root (B3a)

A SPELLS Selection takes five more fields, replaced like the rest (absent =
cleared) and answered on the feature response (`false` / `null` when unused):

| Request field | Response field | Meaning |
|---|---|---|
| `ritualOnly: boolean` | `ritualOnly: boolean` | Only ritual spells can be picked. |
| `attackRollOnly: boolean` | `attackRollOnly: boolean` | Only spells that need an attack roll can be picked. |
| `spellAccess: SpellChoiceAccess` | `spellAccess` (raw) | How the picked spells are available: `ALWAYS`, `AT_WILL` or `LIMITED`. Absent = `ALWAYS`. |
| `spellUses: integer` | `spellUses: integer \| null` | `LIMITED` only: uses of each picked spell, at least 1. |
| `spellRegainAt: RegainAt` | `spellRegainAt` (raw) | `LIMITED` only: `SHORT_REST` or `LONG_REST`. |

`spellClassId` (with `spellLevel`) is now accepted on **every** root: a class,
subclass, species or feat Selection, nested ones included. It must name a
global class or a class of the root's own campaign (a global root can only use
global classes); anything else is answered 400. Unlike the feat-only fields
above, no root is fenced from it.

| Condition | Message |
|---|---|
| `ritualOnly: true`, `attackRollOnly: true`, `spellAccess`, `spellUses` or `spellRegainAt` on a Selection that isn't SPELLS | ritualOnly, attackRollOnly, spellAccess, spellUses and spellRegainAt belong to a Spells Selection |
| `spellAccess: "LIMITED"` without `spellUses` of at least 1, or without `spellRegainAt` | a limited Spells Selection needs spellUses of at least 1 and a spellRegainAt |
| `spellAccess: "LIMITED"` with a `spellRegainAt` other than `SHORT_REST` / `LONG_REST` | spellRegainAt must be SHORT_REST or LONG_REST |
| `spellUses` or `spellRegainAt` without `spellAccess: "LIMITED"` | spellUses and spellRegainAt are only allowed with spellAccess LIMITED |
| `spellClassId` of a class that is neither global nor of the root's campaign (or unknown) | spellClassId must be a global class or a class of this campaign |

## 10. Add / edit / remove an Action

```
POST   /api/{campaignId}/classes/{classId}/features/{featureId}/actions?userId={dmId}
PUT    /api/{campaignId}/classes/{classId}/features/{featureId}/actions/{actionId}?userId={dmId}
DELETE /api/{campaignId}/classes/{classId}/features/{featureId}/actions/{actionId}?userId={dmId}
```

Body (POST and PUT, same shape — a non-attack example and an attack
example):

```json
{ "actionType": "BONUS_ACTION", "isAttack": false, "name": "Rage", "description": "Rage" }
```

```json
{
  "actionType": "ACTION",
  "isAttack": true,
  "name": "Greataxe Swing",
  "description": "Greataxe Swing",
  "parentActionId": null,
  "mainAbility": "STR",
  "range": 5,
  "durationAmount": 1,
  "durationUnit": "ROUNDS",
  "damages": [{ "die": "D12", "amount": 1, "baseDamage": null, "damageType": "SLASHING" }]
}
```

- `201 Created` (POST) / `200 OK` (PUT, DELETE): the class's full
  refreshed tree.
- `400` on the field rules above (isAttack-dependent fields, Parent/Sub
  rules, at-most-two-Damages). `404` if the class, feature, or (for
  PUT/DELETE) the action doesn't exist under them, or if a given
  `parentActionId` doesn't exist at all.
- Deleting an Action that is itself a "Top" container (has Sub-Actions
  pointing at it) does **not** delete its children — they're left with
  `parentActionId: null` instead of being cascaded away. Re-parent or
  delete them explicitly if that's not what you want.

## 11. Add / edit / remove a Passive

```
POST   /api/{campaignId}/classes/{classId}/features/{featureId}/passives?userId={dmId}
PUT    /api/{campaignId}/classes/{classId}/features/{featureId}/passives/{passiveId}?userId={dmId}
DELETE /api/{campaignId}/classes/{classId}/features/{featureId}/passives/{passiveId}?userId={dmId}
```

Body (POST and PUT, same shape):

```json
{ "name": "Unarmored Defense", "description": "AC = 10 + DEX modifier + CON modifier while not wearing armor.", "effects": [] }
```

A non-empty `effects` field in this request body is rejected with `400`
— a Passive is always created/edited with its effect lists left as-is;
add, edit, or remove individual Effects only through the endpoints in
section 12 below. Sending `effects: []` or omitting it entirely is fine.

- `201 Created` (POST) / `200 OK` (PUT, DELETE): the class's full
  refreshed tree.
- `400` if `name` or `description` is missing/blank, or if `effects` is
  non-empty. `404` if the class or (for PUT/DELETE) the feature or passive
  doesn't exist under it.
- Deleting a Passive deletes every Effect beneath it.

## 12. Add / edit / remove an Effect

```
POST   /api/{campaignId}/classes/{classId}/features/{featureId}/passives/{passiveId}/effects?userId={dmId}
PUT    /api/{campaignId}/classes/{classId}/features/{featureId}/passives/{passiveId}/effects/{effectType}/{effectId}?userId={dmId}
DELETE /api/{campaignId}/classes/{classId}/features/{featureId}/passives/{passiveId}/effects/{effectType}/{effectId}?userId={dmId}
```

**Why PUT/DELETE carry `{effectType}` in the path, unlike Feature/Action's
routes:** `ModificationEffect`/`ConditionEffect`/`SpellEffect` are each
their own database table with their own id sequence, so an `effectId`
alone is ambiguous — id `40` might be a `ModificationEffect` in one Passive
and a `ConditionEffect` in another. `{effectType}` is one of `MODIFICATION`,
`CONDITION`, `SPELL`, `PROFICIENCY` (exact `EffectType` spelling); anything else is a
`400`. `POST` doesn't need it in the path since the body's `effectType`
field already says which shape to create.

Body (POST and PUT — one example per effect type):

```json
{
  "effectType": "MODIFICATION",
  "targetType": "ADJUSTABLE_VALUE",
  "adjustableValue": "ARMOR_CLASS",
  "type": "SET_BASE",
  "valueSource": "FLAT",
  "flatValue": 10,
  "label": "Unarmored Defense"
}
```

```json
{ "effectType": "CONDITION", "condition": "POISONED", "mode": "IMMUNE" }
```

```json
{
  "effectType": "SPELL",
  "spellId": 42,
  "accessType": "LIMITED",
  "maxUses": 1,
  "regainAt": "LONG_REST"
}
```

```json
{ "effectType": "PROFICIENCY", "category": "ARMOR", "value": "HEAVY_ARMOR", "firstClassOnly": true }
```

A `PROFICIENCY` effect comes back in the passive's `effects` array (after
any modification, condition and spell effects) as:

```json
{
  "id": 7,
  "effectType": "PROFICIENCY",
  "category": "ARMOR",
  "value": "HEAVY_ARMOR",
  "skillDefinitionId": null,
  "level": null,
  "firstClassOnly": true
}
```

- `201 Created` (POST) / `200 OK` (PUT, DELETE): the class's full
  refreshed tree.
- `400` on the field rules above, or if the PUT URL's `{effectType}`
  doesn't match the body's `effectType`. `404` if the class, feature,
  passive, or (for PUT/DELETE) the effect doesn't exist under them, or if
  `{effectType}` doesn't resolve to an id that actually exists as that
  type.

---

## 13. Backgrounds (Part C1)

```
GET    /api/{campaignId}/backgrounds?userId={dmId}
GET    /api/{campaignId}/backgrounds/{backgroundId}?userId={dmId}
POST   /api/{campaignId}/backgrounds?userId={dmId}
PUT    /api/{campaignId}/backgrounds/{backgroundId}?userId={dmId}
DELETE /api/{campaignId}/backgrounds/{backgroundId}?userId={dmId}
```

DM-only like everything above (404 unknown campaign, 403 non-DM). A background
is **global** (`campaignId: null`, seeded, read-only) or homebrew to one
campaign. The list answers the globals first, then the campaign's own, each in
id order, as `[{ id, name, global }]`. Get answers any global or the
campaign's own; another campaign's id is a `404`. PUT, DELETE and every tree
route below answer `404` for a global or another campaign's background.

```json
{
  "id": 5, "campaignId": 1, "global": false,
  "name": "Soldier (Nox)", "description": "…", "gold": 10,
  "features": [ /* FeatureDTO, as endpoint 9 */ ],
  "equipment": [
    { "id": 31, "quantity": 1, "label": "A weapon of your choice",
      "items": [ { "id": 8, "name": "Shortsword" }, { "id": 9, "name": "Dagger" } ] },
    { "id": 32, "quantity": 3, "label": null, "items": [ { "id": 12, "name": "Rope" } ] }
  ]
}
```

`gold` is gold pieces only. A row with one item is fixed equipment; several
items are a choice of one. **Row ids are not stable:** a PUT replaces the
whole list, so every row gets a new id (never store one).

Request body (POST and PUT): `{ name, description, gold, equipment: [{ quantity, label, itemIds }] }`.
`name` is required (at most 120 characters). On POST a missing `gold` is 0
and missing `equipment` is `[]`; **PUT is a full replace and requires both**
(`400 gold and equipment are required`; send `[]` for none). A missing
`quantity` means 1. Items must be global or this campaign's.

| Case | Status and message |
|---|---|
| name missing or blank | 400 `name is required` |
| name over 120 characters | 400 `name must be at most 120 characters` |
| `gold` below 0 | 400 `gold can't be negative` |
| a row with no `itemIds` (or a null row) | 400 `an equipment row needs at least one item` |
| `quantity` below 1 | 400 `quantity must be at least 1` |
| a `label` over 255 characters | 400 `label must be at most 255 characters` |
| an item id that is unknown, null or another campaign's | 400 `Unknown item.` |
| the same item twice in one row | 400 `an item is listed twice in one equipment row` |
| name equals a global's (trimmed, case-insensitive) | 409 `Acolyte is an SRD background; use a different name, e.g. 'Acolyte (Homebrew)'` |
| name equals another of this campaign's | 409 `a background named 'X' already exists in this campaign` |

Everything is validated before anything is changed: a rejected PUT leaves the
stored background as it was. Deleting a background deletes its parts and
equipment rows (not the catalogue items). Deleting a background that
characters use answers `409 This background has N characters; remove it from
them first.` (`character` when N is 1). Removing a part, or narrowing a choice,
that a character has picked answers 409 too: `a character has picked 'X' or
something inside it; it can't be deleted`, `a character made N picks for 'X';
it can't allow fewer`, or `a character picked 'V' for 'X'; keep it in the
allowed list`. Deleting a **catalogue item** that
a background's equipment names answers `409 this item is used by a
background's starting equipment; remove it there first`.

The background's parts are the feature tree routes of endpoint 9 (and
10-12), with `backgrounds/{backgroundId}` in place of `classes/{classId}`:

```
POST   …/backgrounds/{id}/features              PUT/DELETE …/features/{featureId}
POST   …/backgrounds/{id}/features/{choiceId}/options
POST   …/features/{featureId}/actions           PUT/DELETE …/actions/{actionId}
POST   …/features/{featureId}/passives          PUT/DELETE …/passives/{passiveId}
POST   …/passives/{passiveId}/effects           PUT/DELETE …/effects/{effectType}/{effectId}
```

Each answers the full refreshed background. Every part is stored at level 1
whatever `level` is sent. A Selection's options are flat: there is no nested
`/selections` route, and a `SUBCLASS_SELECTION` feature is a `400 a
background can't have a Subclass Selection feature`.

A background's `CHOICE` is **Options or Proficiency only**: a `selectionType`
of `ABILITY`, `SPELLS` or `FEAT` is a `400 a background's choice is Options or
Proficiency` (all proficiency categories are allowed). It has **exactly one
`pickCounts` row, and that row must be at level 1** (every part is stored at
level 1); anything else is a `400 a background's choice has exactly one
pickCounts row, at level 1`. Both rules apply on POST and PUT of a feature.

---

## Seeded reference data (MUSYNC-133, MUSYNC-170)

Every **newly created** campaign automatically gets a "Barbarian
(Homebrew)" class seeded with Features for levels 1-5 (Rage, Unarmored
Defense, Danger Sense, Extra Attack, Fast Movement), matching the epic's
seed-data table. Since class-model-merge, this homebrew class replaces
the global "Barbarian" seeded by `GlobalClassSeeder` (`replacesClassId`
points at it) — a global class can't be named "Barbarian" *and* carry
campaign-editable Features, so the campaign gets its own copy the DM can
edit, and PDF imports of "Barbarian" still resolve to it via D8. This
happens once, at campaign-creation time — it is not re-run or backfilled.

The "Unarmored Defense" Feature additionally carries one Passive (also
named "Unarmored Defense") with the three `ModificationEffect`s shown in
the Data Shape example above — the reference proof that the Passive/Effect
model round-trips end to end. "Danger Sense" and "Fast Movement" remain
plain Features with **no** Passive attached: Danger Sense needs advantage
on a *saving throw*, which `ConditionEffect`'s `ADVANTAGE_AGAINST` mode
doesn't cover (conditions only), and Fast Movement needs a "not wearing
heavy armor" conditional gate that this model has no way to express at
all (see Open Items below and MUSYNC-166's own deferred-scope list).

---

## Open items for the FE worker to flag back if wrong

1. **Seed data doesn't backfill existing campaigns.** Any campaign created
   before this backend change deploys has no Barbarian and never will
   unless a DM creates one manually, or a one-off migration is run later.
   Flag it if existing campaigns need this retroactively.
2. **`Rage`'s seeded `maxUses` is a fixed `2`, not the real PHB
   progression** (2/3/4/5/6→unlimited as the Barbarian levels up) — the
   schema has no notion of a level-scaling formula, only a single static
   `maxUses` per Feature. If DM-Space needs to show/edit a per-level
   progression for limited-use resources, that's a schema change beyond
   this plan's scope.
3. **Every Class/Feature/Action endpoint (including reads) is DM-only.**
   If any part of the FE needs a non-DM (e.g. a player) to ever read class
   data — for character creation, say — that's not supported yet; flag it
   rather than assuming a future story covers it.
4. **List endpoint isn't paginated and always returns full nested data.**
   Fine for the expected handful of homebrew classes per campaign; flag if
   DM-Space needs to browse a large number of classes.
5. **No target/AoE modeling** (per the epic's explicit scope) — every
   Action is implicitly single-target. Don't build a target-picker against
   this API yet.
6. **Passive/Effect is a template, not a live effect.** Nothing in this
   epic writes a `Modification`, `DefenseEntry`, or `CharacterSpell` row
   onto an actual character — these routes only manage the DM-authored
   template that sits on a class Feature. Materialising a granted
   Feature's Passives onto a character (so they actually affect AC, grant
   conditions, or unlock spells) is a separate, not-yet-built epic. Don't
   build character-facing UI against this data expecting it to already be
   "live".
7. **No conditional activation, level scaling, or proficiency-level
   effects.** A Passive's Effects are always-on the moment the Feature's
   level is reached — there's no way to express "only while not wearing
   armor" (Unarmored Defense, Fast Movement) or "+1 per class level".
   Expertise/Jack-of-All-Trades-style proficiency changes aren't
   Modifications at all in this model (see the Modifications epic) and
   have no Effect type here either.
8. **`ADVANTAGE_AGAINST` covers conditions only, not saving throws.**
   Danger Sense (advantage on Dexterity saving throws) can't be expressed
   by any Effect type yet — flag it if DM-Space needs to seed or author
   that kind of Passive.
