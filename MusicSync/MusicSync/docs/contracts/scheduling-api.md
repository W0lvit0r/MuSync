# Scheduling — Backend API Contract

Covers the BE work for epic **MUSYNC-51 "Scheduling"**: Data Model &
Persistence (MUSYNC-55 — schema MUSYNC-56, upsert MUSYNC-57, get MUSYNC-58,
calc logic MUSYNC-59), plus the DM-only endpoints from DM-View (MUSYNC-67 —
strike-outs MUSYNC-68, possible-dates MUSYNC-70). Backs the Player-View
(MUSYNC-60) and DM-View (MUSYNC-67) stories.

## Conventions shared with the rest of the API

- Every `/api/**` route requires the existing `Authorization: Bearer <jwt>`
  header (checked by `JwtInterceptor`); it does **not** identify the caller.
- The caller's identity is always passed explicitly as a `userId` query
  param, exactly like every other endpoint in this API.
- "DM" means `CampaignAuthUtils.isDungeonMaster` — the campaign's `owner`
  only, **not** co-owners. Same rule as every other DM-gated endpoint.
- Error bodies are `{"message": "..."}` on 400/403/404 unless noted.
- Dates and times are plain ISO-8601 strings with no timezone offset:
  `"2026-09-07"` for a date, `"19:30:00"` for a time. There's no timezone
  conversion anywhere in this feature — see open item #3.
- Weekdays are the full English day name, upper-case: `"MONDAY"` …
  `"SUNDAY"` (`java.time.DayOfWeek`'s own serialization).

---

## 1. Get a player's scheduling sheet

```
GET /api/{campaignId}/scheduling-sheet?userId={playerId}
```

`200 OK`, **always** — even if this player has never saved anything.
Every one of the 3 lists is **sparse**: only entries that have actually
been saved appear in it.

```json
{
  "dayColors": [
    { "date": "2026-09-07", "color": "GREEN" },
    { "date": "2026-09-09", "color": "RED" }
  ],
  "weekdayRules": [
    { "dayOfWeek": "MONDAY", "startTime": "19:30:00", "endTime": "23:00:00", "allDay": false },
    { "dayOfWeek": "SATURDAY", "startTime": null, "endTime": null, "allDay": true }
  ],
  "dayOverrides": [
    { "date": "2026-09-09", "startTime": "17:00:00", "endTime": "22:00:00" }
  ]
}
```

`color` is one of `"GREEN"`, `"YELLOW"`, `"RED"`. A weekday missing from
`weekdayRules` means the player hasn't configured that weekday yet —
render it blank, same as a never-saved day. A date missing from
`dayOverrides` means "use the weekday rule" for that date. Both of these
"missing" cases are treated as **non-restraining** by the calculation —
see open item #1.

Use this on mount for the Player-View (MUSYNC-65).

---

## 2. Save a player's scheduling sheet

```
POST /api/{campaignId}/scheduling-sheet?userId={playerId}
body: <same 3-list shape as the GET response above>
```

This is the SAVE button's single request (MUSYNC-66). Each of the 3 lists
is independently optional — omit a category entirely (`null`, or leave the
key out) to leave it untouched. In practice the SAVE button should just
send the form's current full state for all 3 every time; there's no need
to diff.

Per-list validation, all-or-nothing (a `400` saves nothing in the request):

- **dayColors** — `date` and `color` both required per entry. Duplicate
  `date` in the same request → `400`.
- **weekdayRules** — `dayOfWeek` required per entry. If `allDay` is
  `false`, `startTime` and `endTime` are both required and `startTime`
  must be before `endTime`. If `allDay` is `true`, any `startTime`/
  `endTime` you send are **ignored** and stored as `null` — don't expect
  the server to echo back times for an all-day weekday. Duplicate
  `dayOfWeek` → `400`.
- **dayOverrides** — `date` required per entry. Send **both**
  `startTime`/`endTime` to set or replace that date's override; send
  **both as `null`** to clear it, which reverts that date back to the
  weekday rule — this is how MUSYNC-64's "leave both fields empty" is
  implemented. Sending only one of the two → `400`. `startTime` must be
  before `endTime` when both are present. Duplicate `date` → `400`.

This endpoint only ever **upserts** (or, for a `dayOverrides` entry sent
with both times `null`, deletes that one override row). There's no way to
bulk-clear a whole category, or to "unset" a day's color back to nothing
once picked — flag it if the Player-View needs either.

- `200 OK` with the **full, refreshed** sheet — same shape as the GET
  above, not just what you just sent. Use it to resync form state instead
  of re-fetching.
- `400` per the rules above.
- `404` if the campaign doesn't exist.
- `409` on a rare concurrent double-submit for the same entry — retry.

---

## 3. Get / toggle DM day strike-outs

```
GET /api/{campaignId}/scheduling-strikeouts?userId={callerId}
```

Open to **any** campaign member, not DM-only — the Player-View needs this
too, to grey out struck-out days (MUSYNC-62). `200 OK`, always:

```json
["2026-09-10", "2026-09-24"]
```

Sorted ascending; an empty array means nothing's struck out.

```
POST /api/{campaignId}/scheduling-strikeouts?userId={dmId}
body: { "date": "2026-09-10" }
```

DM-only — `403` if the caller isn't the campaign's DM. **Toggles** the
date: strikes it out if it wasn't struck out, un-strikes it if it was —
there's no separate add/remove action, just click-to-toggle (MUSYNC-69).

- `200 OK` with the **full, refreshed** list — same shape as the GET
  above. Use it to resync the calendar instead of re-fetching.
- `400` if `date` is missing.
- `404` if the campaign doesn't exist.

---

## 4. DM: possible session dates/times

```
GET /api/{campaignId}/scheduling-possible-dates?userId={dmId}&playerIds=12,34,57
```

DM-only — `403` if the caller isn't the DM. `playerIds` is optional and
comma-separated; omit it to consider every campaign member. Any id that
isn't actually a member of this campaign → `400`.

`200 OK`:

```json
[
  { "date": "2026-09-08", "startTime": "19:30:00", "endTime": "22:00:00", "allDay": false },
  { "date": "2026-09-13", "startTime": null, "endTime": null, "allDay": true }
]
```

One entry per day (within the current-month-through-next-month horizon —
the same 2-month window the Player-View calendar shows) where **every**
considered player has *some* overlapping window that day. `allDay: true`
means every considered player is non-restraining that day (e.g. everyone
picked All-Day for Saturday) — there's no time to display; treat it as
"any time works." A day is left out of the array entirely if:

- it's struck out by the DM, or
- any considered player is unavailable that day (color `RED`, or the
  player never set a color for that day at all — see open item #2), or
- the considered players' time windows don't overlap.

Re-call this endpoint whenever the DM's player selection changes
(MUSYNC-71/72) — there's no live-update channel, same as every other
polled feature in this API.

---

## Open items for the FE worker to flag back if wrong

1. A weekday with no saved `WeekdayRule`, or a date with no saved
   `DayTimeOverride`, is treated by the calculation as **non-restraining**
   (the same as if the player had explicitly checked All-Day), not as
   "unavailable." In practice this means a brand-new player who hasn't
   touched the weekday-rules panel yet reads as available all day, every
   day, until they save at least one rule. Confirm this is the intended
   default rather than "nothing configured = no time constraint info."
2. A calendar day the player has never picked a color for is treated as
   **unavailable** for the DM's possible-dates search (same bucket as an
   explicit `RED`), not as "available, no data yet." This directly
   mirrors MUSYNC-70's "not RED" wording, but confirm an unset day
   shouldn't be allowed to count as a green day.
3. The possible-dates horizon (current month + next month) and the
   "today" it's computed from are the **server's** clock, with no
   timezone parameter anywhere in this feature. Flag it if players/DMs
   across timezones need explicit timezone handling instead.
4. There's no endpoint in this API that returns campaign members as
   hydrated player objects (name, etc.) for the DM's player-selection
   checklist (MUSYNC-71) — only `GET /api/campaigns/{id}` exists, and it
   returns bare `userIds`/`coOwnerIds`, not names. The FE will need to
   cross-reference `GET /api/users/{id}` per id, or ask for a dedicated
   endpoint if that ends up too chatty for a full player list.
5. No WebSocket push for either the strike-out list or the possible-dates
   list — both are plain REST, poll/fetch-on-view only.
