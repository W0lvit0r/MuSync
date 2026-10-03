# Spells API (Backend)

Covers the `[BE]` subtasks of epic **MUSYNC-148 "Data Model - Spells and
Spelllists"**: the `Spell`, `SpellList`, and `CharacterSpell` entities,
DM-Area CRUD for the first two, character-facing known/prepared tracking
for the third, and a one-time Open5e SRD import.

## Conventions shared with the rest of the API

- Every `/api/**` route requires the existing `Authorization: Bearer <jwt>`
  header (checked by `JwtInterceptor`); it does **not** identify the caller.
- The caller's identity is passed explicitly as a `userId` query param on
  every endpoint except `POST /spells/import` (no campaign context to
  check against). `GET /{campaignId}/spells` requires `userId` too, but
  checks **campaign membership** rather than DM status.
- Spell and SpellList endpoints are **DM-only** except the spell search
  endpoint, which is open to any member of the campaign. "DM" means the
  campaign's `owner` only, **not** co-owners — same rule as every other
  DM-gated endpoint in this API.
- CharacterSpell endpoints are **owner-only**: only the character's
  `ownerId` may add, update, remove, or list its known/prepared spells —
  not the campaign's DM.
- Error bodies are `{"message": "..."}` on 400/403/404/409 unless noted.
- `404` if `campaignId` doesn't exist, checked before the DM/owner check.
  `403 {"message": "..."}` if the caller fails that check.

---

## Data shape

A `Spell` is either global (seeded once from the SRD, shared by every
campaign) or homebrew (created by one campaign's DM, visible only there).
`campaignId` is `null` for global spells.

```json
{
  "id": 42,
  "campaignId": null,
  "name": "Fireball",
  "level": 3,
  "school": "EVOCATION",
  "castingTime": "ACTION",
  "castingTimeAmount": 1,
  "rangeType": "RANGED",
  "rangeFeet": 150,
  "areaOfEffectShape": "SPHERE",
  "areaOfEffectSize": 20,
  "areaOfEffectSize2": null,
  "verbalComponent": true,
  "somaticComponent": true,
  "materialComponent": true,
  "materialDescription": "A tiny ball of bat guano and sulfur.",
  "concentration": false,
  "ritual": false,
  "duration": 0,
  "durationUnit": "INSTANTANEOUS",
  "description": "A bright streak flashes from your pointing finger...",
  "higherLevelDescription": "When you cast this spell using a spell slot of 4th level or higher..."
}
```

A `SpellList` groups spells for one or more `Class`es -- global (SRD) or
this campaign's own homebrew, both the same entity and the same wire
shape since the class-model merge (D10; see `classes-api.md`'s Data
shape section). Always belongs to exactly one campaign.

```json
{
  "id": 7,
  "campaignId": 1,
  "name": "Standard Wizard List",
  "classes": [{ "id": 3, "name": "Wizard" }, { "id": 12, "name": "Runeblade" }],
  "spells": [{ "id": 42, "name": "Fireball" }]
}
```

A `CharacterSpell` tracks whether one character knows and/or has
prepared one spell.

```json
{
  "id": 100,
  "spellId": 42,
  "spellName": "Fireball",
  "known": true,
  "prepared": true
}
```

---

## Spell endpoints

### `GET /api/{campaignId}/spells`

Query params: `userId` (**required**) plus the optional filters `name`
(substring, case-insensitive; blank = no filter; `%`/`_` are matched
literally), `level` (exact match), and `school` (exact match, one of
`SpellSchool`), and the paging params `page` (0-based, default `0`) and
`size` (default `20`, max `100`).
Returns global spells plus this campaign's homebrew spells, sorted by
`level` ascending, then `name` ascending (case-insensitive), then `id`
ascending as a stable tiebreaker. No DM check
-- but the caller must be a **member** of the campaign (present in its
`users` list; the DM always is). `404` if `campaignId` doesn't exist,
checked first; `403` if `userId` isn't a member — otherwise any
authenticated caller could read any campaign's private homebrew spells
by iterating `campaignId`. `400` if `page < 0` or `size` is outside
`1..100` (checked after the membership check).

Response:

```json
{
  "content": [ { "id": 42, "campaignId": null, "name": "Fireball", "...": "full Spell shape" } ],
  "page": 0,
  "size": 20,
  "totalElements": 312,
  "totalPages": 16
}
```

A `page` past the end returns `200` with an empty `content`.

### `GET /api/{campaignId}/spells/summary`

Query param: `userId` (**required**). Same `404`/membership-`403` rules
as the search. Returns **every** accessible spell (global + this
campaign's homebrew), unpaged, in the same order as the search, as slim
rows -- meant for pickers and for resolving spell names from ids:

```json
[{ "id": 42, "campaignId": null, "name": "Fireball", "level": 3 }]
```

### `POST /api/{campaignId}/spells`

DM-only. Body: a `Spell` shape minus `id`/`campaignId` (see Data shape
above). `409` if a spell with that name already exists in this campaign.
Always creates a homebrew spell (`campaignId` set from the path) --
there is no endpoint that creates a global spell; only the importer does.

### `PUT /api/{campaignId}/spells/{spellId}`

DM-only. Same body shape as create. `404` if `spellId` doesn't exist
**as a homebrew spell in this campaign** -- global spells can't be
edited through this endpoint. `409` on a name collision with a different
existing spell in the same campaign.

### `DELETE /api/{campaignId}/spells/{spellId}`

DM-only. Same "homebrew spell in this campaign only" `404` rule as
update.

`409` if the spell is still referenced — by a SpellList, as a
character's known/prepared spell, by a class passive's `SPELL`
effect, by a pick of a character's feat, or (B3a) by a character's pick
in a class, subclass or species spell choice (`this spell is still
picked by one or more characters`). Each case has its own message. The reference is **not** cleaned
up automatically: silently editing a DM's spell lists, deleting a
player's `CharacterSpell` rows or changing a class passive would be
destructive, so the caller has to remove the spell from those places
first and retry.

### `POST /api/spells/import`

Fetches every SRD spell from Open5e (`document__key=srd-2014`) and
inserts any not already present (matched by name, case-insensitive,
among global spells). Idempotent -- safe to re-run. No `campaignId`,
no DM check. Response:
`{"imported": <int>, "skipped": <int>, "failed": <int>, "total": <int>}`.

A single unmappable record doesn't abort the run: each spell is imported
inside its own `try/catch`, and a failure increments `failed`, is logged
with the spell's name, and the import moves on. Because the import is
idempotent, re-running it after a partial failure is always safe.

Some imported spells will have `areaOfEffectShape: "NONE"` even though
they're well-known AoE spells (e.g. Lightning Bolt) -- Open5e's live
data doesn't structurally expose AoE shape/size for every spell. These
need the epic's manual post-import review, and that review is **not**
exposed through any endpoint in this epic: `PUT
/api/{campaignId}/spells/{spellId}` can only ever match a *homebrew*
spell in the given campaign, and every imported SRD spell is global
(`campaignId == null`), so no API path edits one. The cleanup is a
one-time, direct-database data correction (a manual SQL `UPDATE` against
the handful of affected global spell rows), performed outside the API --
the same treatment as any other one-time seed-data fix. Accepted,
intentional scope for this epic; adding a global-spell edit endpoint is
deliberately deferred.

---

## SpellList endpoints

All DM-only.

**A class's spells in a campaign (B3a).** The seeded standard class lists
(`class_spells`, global) always count; a campaign's spell lists only ever
*add* to them. A homebrew class that replaces a global class (`replacesClass`)
has the global's seeded list and the global's campaign lists, plus its own
campaign lists. This one rule feeds the character spellbook's `available`
spells, the PDF import's spell-class filter and the editor's spell list
(`GET /api/{campaignId}/character-catalog/spells`, see
`character-sheet-api.md` 5a-2). A campaign with no spell list at all
therefore still has full seeded class lists.

### `GET /api/{campaignId}/spelllists`

Lists every SpellList in this campaign.

### `GET /api/{campaignId}/spelllists/{listId}`

`404` if `listId` doesn't exist in this campaign.

### `POST /api/{campaignId}/spelllists`

Body: `{"name": "..."}`. Creates an empty list (no classes/spells yet --
attach those via the two sub-resource endpoints below). `409` on a name
collision within the campaign.

### `PUT /api/{campaignId}/spelllists/{listId}`

Renames the list. Same body/conflict rules as create.

### `DELETE /api/{campaignId}/spelllists/{listId}`

### `PUT /api/{campaignId}/spelllists/{listId}/classes`

Body: `{"classIds": [<Long>]}` -- one flat list of class ids, global or
this campaign's own homebrew, since the class-model merge (D10).
Replaces the full set (not a merge/append). `400 {"message": "classIds is
required"}` if `classIds` is missing. `400 {"message": "one or more class
ids are neither global classes nor classes of this campaign"}` if any id
doesn't exist, or is a homebrew class belonging to a different campaign.

**Pre-merge shape, verbatim `400`.** The old two-list body --
`{"globalClassIds": [...], "homebrewClassIds": [...]}` -- is no longer
accepted. If either key is present (non-`null`) in the request, that's
read as an out-of-date client rather than "no classes", so it doesn't
silently wipe the list: `400 {"message": "This app version is out of
date. Update the app to edit spell-list classes."}`. This check runs
before the `classIds` checks above.

### `PUT /api/{campaignId}/spelllists/{listId}/spells`

Body: `{"spellIds": [<Long>]}`. Replaces the full set. `400` if any
spell id doesn't exist, or is a homebrew spell belonging to a different
campaign (global spells are always allowed).

Both sub-resource endpoints also answer `400 {"message": "one or more
ids are null"}` if the id array contains a `null` element.

---

## CharacterSpell endpoints

All owner-only (the character's `ownerId`, not the campaign's DM).
Nested under `campaignId` for path consistency with
`/api/{campaignId}/characters`; `404` if the character doesn't belong
to that campaign.

### `GET /api/{campaignId}/characters/{characterId}/spells`

### `POST /api/{campaignId}/characters/{characterId}/spells`

Body: `{"spellId": <Long>, "known": <boolean>, "prepared": <boolean>}`
-- all three required. `404` if `spellId` doesn't exist or isn't
accessible in this campaign (global, or this campaign's own homebrew).
`409` if this character already has that spell.

### `PATCH /api/{campaignId}/characters/{characterId}/spells/{spellId}`

Body: `{"known": <boolean>?, "prepared": <boolean>?}` -- both optional,
only provided fields change. `404` if the character doesn't have that
spell yet (use `POST` first).

### `DELETE /api/{campaignId}/characters/{characterId}/spells/{spellId}`
