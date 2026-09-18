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

A `Class` is a DM-authored, **per-campaign** container of `Feature`s; each
`Feature` has zero or more `Action`s; an `Action` that is an attack
(`isAttack: true`) carries up to two `Damage`s plus targeting/timing
fields. Every mutation below returns the **full, refreshed `Class`** (the
whole tree, not just the piece you changed) — same "return the whole
parent" convention as the consent-sheet save endpoint — so re-render your
whole view from the response instead of patching state locally.

```json
{
  "id": 1,
  "campaignId": 1,
  "name": "Barbarian",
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
- `EffectType` (wire discriminator for the `effects` array): `MODIFICATION`, `CONDITION`, `SPELL`
- `ModificationTargetType`: `ADJUSTABLE_VALUE`, `SKILL`, `SAVING_THROW`, `SPEED`, `SENSE`
- `AdjustableValue` (required on every `ModificationEffect` with
  `targetType: "ADJUSTABLE_VALUE"`): `STRENGTH`, `DEXTERITY`,
  `CONSTITUTION`, `INTELLIGENCE`, `WISDOM`, `CHARISMA`, `ARMOR_CLASS`,
  `INITIATIVE`
- `ValueSource`: `FLAT`, `ABILITY_MODIFIER`, `PROFICIENCY_BONUS`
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
  three shapes it is — this is how the FE (and Jackson) tell
  `ModificationEffect`/`ConditionEffect`/`SpellEffect` apart in the mixed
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

---

## 1. List a campaign's classes

```
GET /api/{campaignId}/classes?userId={dmId}
```

`200 OK` with an array of the full shape above (each entry's `features`
fully populated, same as endpoint 2) — not paginated, not a summary. Given
the expected number of homebrew classes per campaign, this returns
everything in one call; flag it if a campaign ever needs enough classes
that this becomes a problem.

## 2. Get one class

```
GET /api/{campaignId}/classes/{classId}?userId={dmId}
```

`200 OK` with the full shape above. `404` if `classId` doesn't exist, or
exists but belongs to a different campaign (never a cross-campaign leak).

## 3. Create a class

```
POST /api/{campaignId}/classes?userId={dmId}
body: { "name": "Barbarian" }
```

- `201 Created`: the new class (empty `features: []`).
- `400` if `name` is missing/blank.
- `409` if a class with that name (case-insensitive) already exists in
  this campaign.
- **Back-links matching character class entries (BE-3).** Any character
  class entry in this campaign that has no campaign class linked yet
  (the internal `class_id` back-link — separate from, and unrelated to,
  the `classDefinitionId` seeded-lookup field on the character sheet;
  not currently exposed on any character-facing wire format) whose
  parsed name matches this new class's name, case-insensitively, is
  linked to it now. This only repairs characters imported *before* the
  class existed — re-uploading a PDF is not a recovery path (see
  `character-sheet-api.md` open item 1).

## 4. Rename a class

```
PUT /api/{campaignId}/classes/{classId}?userId={dmId}
body: { "name": "Berserker" }
```

- `200 OK`: the refreshed class.
- `400`/`409`/`404` same rules as create (the `409` check excludes the
  class's own current name, so renaming to the same name is a no-op, not
  a conflict).
- **Does not re-run the back-link repair (BE-3).** Unlike create, a
  rename never links or unlinks character class entries — even entries
  that would now match the new name, or would no longer match the old
  one. This is deliberate: releasing entries that no longer match would
  silently strip a character's Features once BE-4 materialises them.

## 5. Delete a class

```
DELETE /api/{campaignId}/classes/{classId}?userId={dmId}
```

`200 OK` with no body. Deletes every Feature/Action/Damage beneath it —
this is a hard, cascading delete with no confirmation step server-side;
put one in the UI.

`409 {"message": "..."}` if the class is still attached to one or more
SpellLists (see `spells-api.md`). The cascade deliberately stops at the
module boundary: the DM has to detach the class from those lists first
rather than have them edited silently.

**Character class entries survive the delete (BE-3).** Any character
class entry linked to this class (the internal `class_id` back-link —
not currently exposed on any character-facing wire format) is left in
place with that link cleared, not deleted or orphaned — the FK is
`ON DELETE SET NULL` at the database level. The character keeps its
level and its parsed `className`; it just stops resolving to this
class's Features.

## 6. Add / edit / remove a Feature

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

## 7. Add / edit / remove an Action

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

## 8. Add / edit / remove a Passive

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
section 9 below. Sending `effects: []` or omitting it entirely is fine.

- `201 Created` (POST) / `200 OK` (PUT, DELETE): the class's full
  refreshed tree.
- `400` if `name` or `description` is missing/blank, or if `effects` is
  non-empty. `404` if the class or (for PUT/DELETE) the feature or passive
  doesn't exist under it.
- Deleting a Passive deletes every Effect beneath it.

## 9. Add / edit / remove an Effect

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
`CONDITION`, `SPELL` (exact `EffectType` spelling); anything else is a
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

- `201 Created` (POST) / `200 OK` (PUT, DELETE): the class's full
  refreshed tree.
- `400` on the field rules above, or if the PUT URL's `{effectType}`
  doesn't match the body's `effectType`. `404` if the class, feature,
  passive, or (for PUT/DELETE) the effect doesn't exist under them, or if
  `{effectType}` doesn't resolve to an id that actually exists as that
  type.

---

## Seeded reference data (MUSYNC-133, MUSYNC-170)

Every **newly created** campaign automatically gets a "Barbarian" class
seeded with Features for levels 1-5 (Rage, Unarmored Defense, Danger
Sense, Extra Attack, Fast Movement), matching the epic's seed-data table.
This happens once, at campaign-creation time — it is not re-run or
backfilled.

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
6. **Two unrelated "class" concepts now exist in the backend.** The
   `ClassDefinition` entity (Cleric/Wizard/etc., seeded for the
   Character-Sheet PDF importer, exposed via `CharacterDTO.classes[]`) is
   completely separate from this epic's `Class` — same word, no link
   between them, and creating/renaming/deleting a `Class` here never
   touches `ClassDefinition` or `classDefinitionId`. **Update (BE-3):** a
   character's individual class *entry* (not `ClassDefinition` itself)
   now can link to a `Class` here — see section 3's back-link note and
   `character-sheet-api.md`. That link is metadata only: creating this
   `Class` doesn't yet change anything a player sees, since nothing reads
   the link back onto the character sheet or its abilities (that's
   deferred, like item 7 below). Flag it if DM-Space content is expected
   to drive character sheets more directly than that.
7. **Passive/Effect is a template, not a live effect.** Nothing in this
   epic writes a `Modification`, `DefenseEntry`, or `CharacterSpell` row
   onto an actual character — these routes only manage the DM-authored
   template that sits on a class Feature. Materialising a granted
   Feature's Passives onto a character (so they actually affect AC, grant
   conditions, or unlock spells) is a separate, not-yet-built epic. Don't
   build character-facing UI against this data expecting it to already be
   "live".
8. **No conditional activation, level scaling, or proficiency-level
   effects.** A Passive's Effects are always-on the moment the Feature's
   level is reached — there's no way to express "only while not wearing
   armor" (Unarmored Defense, Fast Movement) or "+1 per class level".
   Expertise/Jack-of-All-Trades-style proficiency changes aren't
   Modifications at all in this model (see the Modifications epic) and
   have no Effect type here either.
9. **`ADVANTAGE_AGAINST` covers conditions only, not saving throws.**
   Danger Sense (advantage on Dexterity saving throws) can't be expressed
   by any Effect type yet — flag it if DM-Space needs to seed or author
   that kind of Passive.
