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
- Topics are **global**, not per-campaign — every campaign shows the same
  topic list. A DM cannot currently add campaign-specific topics; flag it
  if that turns out to be needed.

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

There's no live-update channel for this yet (no WebSocket topic) — it's
a plain REST poll/fetch-on-view. Flag it if the DM-View needs to refresh
without a manual reload.

---

## Open items for the FE worker to flag back if wrong

1. Topics are global across all campaigns (not DM-customizable per
   campaign) — confirm this matches what MUSYNC-45's mockup/expectations
   assume.
2. The save endpoint is all-or-nothing partial-update (unsent topics are
   left alone, not cleared) — confirm the Save button is expected to send
   the full form state each time rather than a diff; either works against
   this endpoint, but worth confirming intent.
3. No WebSocket push for the DM summary — confirm polling/fetch-on-view is
   acceptable for MUSYNC-48, or tell us if live updates are expected.
