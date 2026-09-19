# Consent-Sheets — Backend API Contract

Covers the BE work for epic **MUSYNC-38 "Consent-Sheets"**: Data Model &
Persistence (MUSYNC-39), backing the Player-View (MUSYNC-44) and DM-View
(MUSYNC-48) stories.

## Conventions shared with the rest of the API

- Every `/api/**` route requires the existing `Authorization: Bearer <jwt>`
  header (checked by `JwtInterceptor`); it does **not** identify the caller.
- The caller's identity is always passed explicitly as a `userId` query
  param, exactly like every other endpoint in this API.
- "DM" means `CampaignAuthUtils.isDungeonMaster` — the campaign's `owner`
  only, **not** co-owners. Same rule as every other DM-gated endpoint.
- Error bodies are `{"message": "..."}` on 400/403/404 unless noted.
- Topics are **per-campaign** since MUSYNC-243. Each campaign owns a list of
  ConsentItems, prefilled from the global template the first time its sheet
  is accessed, and its DM can add, rename and delete them. The global
  `consent_topics` table is now only the prefill source and is never served
  directly.
- The sheet and summary payloads still call the identifier `topicId` and the
  label `topicName`. Those fields carry **ConsentItem** ids. The names were
  kept on purpose so installed clients keep working — an old build fetches
  the sheet, gets campaign item ids in the `topicId` field, and posts the
  same ids back, which still validates. Do not rename them.
- Provisioning is **lazy**: the first request that touches a campaign's
  consent sheet (any of the five endpoints below) copies the active global
  topics into that campaign and re-points its existing selections. It is a
  no-op on every later request.

---

## 1. Get a player's sheet (also: the topic list)

```
GET /api/{campaignId}/consent-sheet?userId={playerId}
```

`200 OK`, **always** — even if this player has never saved anything for
this campaign. One entry per active topic, in display order:

```json
[
  { "topicId": 1, "topicName": "Violence & Gore", "description": "Graphic depictions of violence or bodily harm.", "color": null },
  { "topicId": 2, "topicName": "Character Death", "description": "Player or major NPC characters dying.", "color": "YELLOW" }
]
```

**This one call covers both MUSYNC-45 and MUSYNC-46.** There is no
separate "list topics" endpoint — render one row per array entry, and use
`color` to pre-fill it (`null` = nothing selected yet, i.e. the "no sheet
saved" case from MUSYNC-46 needs no special handling: it's just an array
where every `color` is `null`).

`color` is one of `"GREEN"`, `"YELLOW"`, `"RED"`, or `null`.

Use this endpoint on mount for the Player-View. Call it again after a
successful save if you want the freshest state, though the save response
(below) already returns the same shape.

---

## 2. Save a player's sheet

```
POST /api/{campaignId}/consent-sheet?userId={playerId}
body: { "selections": [ { "topicId": 1, "color": "YELLOW" }, { "topicId": 2, "color": "RED" } ] }
```

Upserts every entry in one call — this is the Save button's single
request (MUSYNC-47). You don't have to send every topic every time; any
topic you omit is left untouched (its previous color, or `null` if never
set). Sending the same `topicId` twice in one request is rejected, not
"last one wins" — send the deduplicated set your form actually has.

- `200 OK` with the player's **full, refreshed** sheet — same shape as
  the GET above (all topics, not just the ones you just sent). Use this
  to sync form state after save instead of re-fetching.
- `400` if:
  - `selections` is missing or empty
  - any entry is missing `topicId` or `color`
  - `color` isn't one of `GREEN`/`YELLOW`/`RED`
  - the same `topicId` appears twice in the request
- `404` if the campaign doesn't exist, or any `topicId` doesn't exist.

On `400`/`404`, nothing in the request was saved (all-or-nothing) — keep
the user's in-progress selections in the form and show the error
(MUSYNC-47).

---

## 3. DM summary (aggregated, flagged topics only)

```
GET /api/{campaignId}/consent-summary?userId={dmId}
```

DM-only. `403` if the caller isn't the campaign's DM.

`200 OK`. One entry **per topic that has at least one YELLOW or RED
selection from any player in the campaign** — topics that are all-GREEN,
or that nobody has answered at all, are omitted entirely (MUSYNC-50's
empty state is just an empty array):

```json
[
  {
    "topicId": 1,
    "topicName": "Violence & Gore",
    "worst": "YELLOW",
    "counts": { "green": 3, "yellow": 1, "red": 0 }
  },
  {
    "topicId": 4,
    "topicName": "Sexism",
    "worst": "RED",
    "counts": { "green": 1, "yellow": 2, "red": 1 }
  }
]
```

`worst` is `RED > YELLOW > GREEN` severity across every selection made
for that topic in the campaign (matches the epic's examples exactly).
`counts` totals every player's selection for that topic, including the
GREENs — use it if you want more detail than just the worst color.

No player identities are included — this is intentionally anonymous to
the DM, matching the feature's intent (nobody should see *who* picked
what, only that something needs a heads-up).

**Order is not meaningful** — don't rely on array order for display.
MUSYNC-49 leaves the sort (severity vs. alphabetical) up to the FE;
sort/group the array client-side however reads best.

**MUSYNC-243 did not change what this endpoint lists.** It still omits any
item that is all-GREEN or that nobody has answered — use section 4's
`GET /consent-items` when you need the full list. It also silently skips
legacy selections that have not been re-pointed onto a ConsentItem (rows
whose original global topic had already been deactivated, so no copy of it
exists to aggregate under).

There's no live-update channel for this yet (no WebSocket topic) — it's
a plain REST poll/fetch-on-view. Flag it if the DM-View needs to refresh
without a manual reload.

---

---

## 4. The campaign's ConsentItem blueprint (DM only)

Every route here is DM-only — `403` if the caller is not the campaign's
`owner`. All four provision the campaign first, so a DM can edit a campaign
whose sheet nobody has opened yet.

### List

```
GET /api/{campaignId}/consent-items?userId={dmId}
```

`200 OK` with every item of the campaign, in display order:

```json
[
  { "id": 10, "name": "Violence & Gore", "description": "Graphic depictions of violence or bodily harm.", "ordering": 1 },
  { "id": 18, "name": "Clowns", "description": null, "ordering": 9 }
]
```

Unlike `/consent-summary`, this lists **all** items — including ones nobody
has answered and ones where everyone picked GREEN. `description` is `null`
for items the DM added without one.

### Add

```
POST /api/{campaignId}/consent-items?userId={dmId}
body: { "name": "Clowns", "description": "Optional, may be omitted or null." }
```

`201 Created` with the created item. The new item is appended: its
`ordering` is the campaign's current maximum plus one, or `1` on an empty
sheet.

### Rename

```
PATCH /api/{campaignId}/consent-items/{itemId}?userId={dmId}
body: { "name": "Gore", "description": "Optional." }
```

`200 OK` with the updated item. **The id does not change, so every player's
existing answer stays attached.** Renaming an item to a genuinely different
meaning therefore silently re-labels those answers — that is a deliberate
MUSYNC-243 decision, not an oversight. An omitted or blank `description`
clears it to `null`.

### Delete

```
DELETE /api/{campaignId}/consent-items/{itemId}?userId={dmId}
```

`204 No Content`. **This is a hard delete: it removes the item and every
player's selection for it, irrecoverably.** The FE must confirm with the DM
and say so before calling this.

### Errors on all four

- `400` — blank/whitespace-only name, or a name over 120 characters.
- `403` — the caller is not the campaign's owner (co-owners are not DMs
  here, same as everywhere else in this API).
- `404` — the campaign does not exist, the item does not exist, or the item
  belongs to a **different** campaign.
- `409` — a topic with that name already exists in this campaign (trimmed,
  case-insensitive). Renaming an item to the name it already has is **not**
  a conflict.

Field limits: `name` is required, trimmed, 1–120 characters.
`description` is optional and at most 500 characters.

---

## Open items for the FE worker to flag back if wrong

1. ~~Topics are global across all campaigns~~ — **resolved by MUSYNC-243.**
   Topics are now per-campaign ConsentItems that the DM can edit; see the
   conventions above and section 4.
2. The save endpoint is all-or-nothing partial-update (unsent topics are
   left alone, not cleared) — confirm the Save button is expected to send
   the full form state each time rather than a diff; either works against
   this endpoint, but worth confirming intent.
3. No WebSocket push for the DM summary — confirm polling/fetch-on-view is
   acceptable for MUSYNC-48, or tell us if live updates are expected.
