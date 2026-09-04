# Player Integration — Backend API Contract

Covers the BE work for epic **MUSYNC-19 "Player integration"**: Player Board
(MUSYNC-31), Song Requests (MUSYNC-33), and PotionCraft Team-Up (MUSYNC-35).

## Conventions shared with the rest of the API

- Every `/api/**` route requires the existing `Authorization: Bearer <jwt>`
  header (checked by `JwtInterceptor`); it does **not** identify the caller.
- The caller's identity is always passed explicitly as a `userId` query
  param, exactly like the existing Inventory/PotionCraft endpoints. There is
  no session/principal to read it from.
- All three features reuse the existing STOMP setup: connect to `/ws`,
  subscribe to `/topic/campaign/{campaignId}/...` for live updates, send to
  `/app/campaign/{campaignId}/...` where noted. No new WebSocket
  infrastructure was added.
- "DM" means `CampaignAuthUtils.isDungeonMaster` — the campaign's `owner`
  only, **not** co-owners. This matches every other DM-gated endpoint in the
  codebase today.
- Error bodies are `{"message": "..."}` on 400/403/404/409 unless noted.

---

## 1. Player Board (MUSYNC-31)

"Currently loaded into the campaign" is a live presence signal, not
persisted membership — it lives only in server memory and resets on
restart (everyone just reconnects).

### Joining/leaving presence (WebSocket)

Send once when a user enters a campaign (not tied to any specific view —
presence is campaign-wide, so send this as soon as the campaign is opened):

```
SEND /app/campaign/{campaignId}/presence/join
body: { "userId": 5 }
```

Optional explicit leave (e.g. on a deliberate "leave campaign" action).
Not required for correctness — closing the tab/losing the connection is
already handled server-side (see below) — but sending it gives an instant
board update instead of waiting for the disconnect to be detected:

```
SEND /app/campaign/{campaignId}/presence/leave
(no body needed)
```

If the connection just drops (tab close, network loss, browser crash), the
server detects it automatically and removes that user without any action
from the client. Multiple tabs for the same user are tracked separately —
closing one tab doesn't remove the user from the board while another tab
for them is still open.

### Live updates (WebSocket)

```
SUBSCRIBE /topic/campaign/{campaignId}/players
```

Fires on every join/leave. Payload is always the **full current list**
(not a delta):

```json
{
  "players": [
    { "userId": 5, "name": "Player One", "dungeonMaster": false },
    { "userId": 99, "name": "DM", "dungeonMaster": true }
  ]
}
```

### Initial snapshot (REST)

Use this to render the board immediately on mount, before the first
WebSocket push arrives:

```
GET /api/{campaignId}/players/online
```

Response: `200 OK`, same array shape as the `players` field above (no
wrapper object):

```json
[
  { "userId": 5, "name": "Player One", "dungeonMaster": false }
]
```

---

## 2. Song Requests (MUSYNC-33)

A "song" is a `musicTrackId` — the same id space `/api/music/all` already
returns (works for both local and remote tracks).

### Create a request (player)

```
POST /api/{campaignId}/song-requests?userId={playerId}
body: { "musicTrackId": 7 }
```

- `201 Created` with the created `SongRequestDTO` (see shape below) on
  success.
- `400` if `musicTrackId` is missing.
- `404` if the campaign or track doesn't exist, or the track is a local
  track belonging to a *different* campaign.

Anyone (not just non-DMs) can create a request — nothing in the ticket
restricts this to players only.

### List pending requests (DM only)

```
GET /api/{campaignId}/song-requests?userId={dmId}
```

`200 OK`, oldest-first:

```json
[
  {
    "id": 50,
    "requestedByUserId": 5,
    "requestedByName": "Player One",
    "musicTrackId": 7,
    "title": "Song A",
    "artist": "Some Artist",
    "sourceType": "REMOTE",
    "requestedAt": "2026-09-05T10:00:00Z"
  }
]
```

`403` if the caller isn't the DM.

### Decline a request (DM only)

```
DELETE /api/{campaignId}/song-requests/{requestId}?userId={dmId}
```

`200 OK` (empty body) on success. `403` if not DM, `404` if the request
doesn't exist in that campaign.

### Play a request (DM only)

```
POST /api/{campaignId}/song-requests/{requestId}/play?userId={dmId}
```

`200 OK` (empty body). Same DM/404 rules as decline. On success, the
request is removed **and** a normal playback event is broadcast on the
existing music channel:

```
SUBSCRIBE /topic/campaign/{campaignId}/music   (already exists — no new subscription needed)
```

```json
{ "action": "PLAY", "trackName": "Song A", "artist": "Some Artist", "forceNoResume": false }
```

**Two things worth flagging explicitly:**

- `trackName` is populated from the track's `title` field (not its raw
  `fileName`). If your player currently matches incoming `PLAY` events by
  `fileName` instead of `title`, tell us — it's a one-line change on our
  side.
- `forceNoResume: false` is the "please resume whatever was playing before,
  after this track ends" signal. **The backend has no server-side playback
  queue at all** — no concept of "currently playing playlist" or position.
  The snapshot-current-position → play the request → resume behavior has
  to be implemented entirely in the player, keyed off this flag. This
  mirrors how `forceNoResume` already works for every other music event;
  we're not introducing new semantics, just relying on the existing ones.

### Live updates (WebSocket)

```
SUBSCRIBE /topic/campaign/{campaignId}/song-requests
```

Fires on create/decline/play. Full snapshot, same shape as the GET list
response, wrapped:

```json
{ "requests": [ /* same SongRequestDTO array as GET */ ] }
```

---

## 3. PotionCraft Team-Up (MUSYNC-35)

Reuses Solo-Brew's dice-roll and DC/hours mechanics. Depends on the Party
Inventory (already shipped) for ingredients — **not** the older
per-player `PlayerIngredientHolding` table Solo-Brew uses.

A session is **LEARNING** if every selected participant currently has
`learned = false` for the recipe, or **BREWING** if all of them have
`learned = true`. Mixed groups are rejected.

### Initiate a Team-Up (DM only)

```
POST /api/potioncraft/{campaignId}/teamup?userId={dmId}
body: { "recipeId": 10, "participantUserIds": [5, 6] }
```

Validation, in order — first failure wins:

| Condition | Status |
|---|---|
| Not the DM | 403 |
| `recipeId` missing | 400 |
| Fewer than 2 or more than 4 participants | 400 |
| Duplicate participant id | 400 |
| Recipe doesn't exist in this campaign | 404 |
| A selected participant is already in another active Team-Up in this campaign | 409 |
| Participants don't all share the same learned-boolean for the recipe | 409 |
| (Brewing mode only) Party Inventory doesn't have enough of an ingredient | 409 |

On success: `201 Created` with the session. **Brewing mode only** — the
ingredients are deducted from the Party Inventory in this same call,
before any dice are rolled (mirrors when `BrewService.start()` deducts
for Solo-Brew). Learning mode never touches ingredients.

```json
{
  "id": 500,
  "campaignId": 1,
  "recipeId": 10,
  "mode": "BREWING",
  "investedHours": 0,
  "brewingProgress": 0,
  "participants": [
    { "userId": 5, "name": "Player One", "lastRoll": null },
    { "userId": 6, "name": "Player Two", "lastRoll": null }
  ],
  "active": true
}
```

`investedHours`/`brewingProgress` are `null` in Learning mode — there's no
shared progress; each participant's own progress lives on their existing
`PlayerRecipeProgress` row, same as Solo-Brew's learning.

### Roll (DM only)

The DM submits **one die+bonus per current participant** in a single
call — this is the "Learn 1 hour" / "Brew 1 hour" button:

```
POST /api/potioncraft/{campaignId}/teamup/{sessionId}/roll?userId={dmId}
body: {
  "rolls": [
    { "userId": 5, "die": "D6", "bonus": 3 },
    { "userId": 6, "die": "D8", "bonus": 1 }
  ]
}
```

`rolls` must cover **exactly** the session's current participants (no
more, no fewer) — 400 otherwise. Same `bonus` range (0–5) validation as
Solo-Brew.

Response shape covers both modes; unused fields are `null`:

```json
{
  "mode": "LEARNING",
  "results": [
    { "userId": 5, "roll": 4, "bonus": 3, "total": 7 },
    { "userId": 6, "roll": 2, "bonus": 1, "total": 3 }
  ],
  "highest": 7,
  "finishedUserIds": [5],
  "investedHours": null,
  "brewingProgress": null,
  "outcome": null,
  "resultItem": null
}
```

- **Learning mode:** `highest` is added to *each* participant's own
  `learnedAmount`. Anyone who crosses the recipe's DC is in
  `finishedUserIds` and leaves the session immediately (removed from
  `participants` on the next broadcast). If everyone finishes, the whole
  session closes.
- **Brewing mode:** `highest` is added to the one shared
  `brewingProgress`. `outcome` is `IN_PROGRESS`, `SUCCESS`, or `FAILED`
  exactly like Solo-Brew's roll response — `SUCCESS` includes
  `resultItem` (the potion, now added to the Party Inventory) and closes
  the session; `FAILED` (ran out of hours) also closes it, with no
  ingredient refund.

### Abort (DM only)

```
POST /api/potioncraft/{campaignId}/teamup/{sessionId}/abort?userId={dmId}
```

`200 OK`, closes the session unconditionally. **Brewing mode**: every
ingredient originally spent is refunded to the Party Inventory in full,
regardless of how many hours were invested — this matches Solo-Brew's
actual `abort()` behavior exactly (verified in code: it has no partial/
halfway forfeiture, always a full refund). **Learning mode**: no
ingredients to refund, just closes.

### Live updates (WebSocket)

```
SUBSCRIBE /topic/campaign/{campaignId}/teamup
```

Broadcasts the full session (same shape as the initiate response) on
every initiate/roll/abort. **When a session ends** (abort, brewing
success/failure, or everyone finished learning), the final broadcast has
`"active": false` — that's the signal to close the modal for every
participant at once, since only the DM gets the roll/abort HTTP response
directly.

---

## Open items for the FE worker to flag back if wrong

1. Song Request `play`: `trackName` = track `title`, not `fileName` —
   confirm this matches what the player currently expects from a `PLAY`
   event.
2. Player Board presence join is sent once per campaign session, not
   re-sent per view — confirm the FE's campaign-entry flow has one clear
   place to fire it.
