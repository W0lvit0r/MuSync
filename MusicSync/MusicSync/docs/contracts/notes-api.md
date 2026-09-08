# Notes — Backend API Contract

Covers the BE work for epic **MUSYNC-73 "Notes"**: Data Model & Persistence
(MUSYNC-74 / MUSYNC-75..80), backing the FE stories Notes Access & Shortcut
(MUSYNC-81), Notes Page Tree / Sidebar (MUSYNC-84) and Notes Page Editor &
Visibility Toggle (MUSYNC-89).

## Conventions shared with the rest of the API

- Every `/api/**` route requires the existing `Authorization: Bearer <jwt>`
  header (checked by `JwtInterceptor`); it does **not** identify the caller.
- The caller's identity is always passed explicitly as a `userId` query
  param, exactly like every other endpoint in this API.
- Error bodies are `{"message": "..."}` on 400/403/404/409 unless noted.
- A page belongs to exactly one owner (`ownerId`, the player who created it)
  and one campaign/party. Only the owner can edit, move, delete, or change
  the visibility of their own page — everything else on that page is
  read-only to other players, even in Party-Notes (MUSYNC-93).
- `content` is stored and returned as an **opaque string** - the backend
  never parses or validates its structure. Pick whatever representation
  you want for the rich-text editor (Markdown, a JSON document, HTML,
  whatever your editor library needs) and just send/receive that string
  as-is (MUSYNC-90 / MUSYNC-95's "worker's call").
- **Visibility invariant:** a page can only be `PUBLIC` if its parent page
  (when it has one) is also `PUBLIC`. This is enforced by the backend in
  both directions - see section 5 - so a `PUBLIC` page with a non-`PUBLIC`
  ancestor can never exist. That also means the party tree (section 1) can
  never contain an "orphaned" public page whose parent is missing: every
  public page's parent, if any, is guaranteed to be in the same response.

---

## 1. Get the page tree (Personal or Party scope)

```
GET /api/{campaignId}/notes?userId={playerId}&scope=personal|party
```

`200 OK`, a forest (array of root pages, each with nested `children`):

```json
[
  {
    "id": 12,
    "ownerId": 5,
    "title": "Session 2",
    "content": "## Recap\n...\n## In-Session\n- ...",
    "parentPageId": null,
    "position": 0,
    "visibility": "PRIVATE",
    "children": [
      {
        "id": 15,
        "ownerId": 5,
        "title": "Spell Management",
        "content": "",
        "parentPageId": 12,
        "position": 0,
        "visibility": "PUBLIC",
        "children": []
      }
    ]
  }
]
```

- `scope=personal`: every page owned by `userId` (both `PRIVATE` and
  `PUBLIC`), full tree - this is what MUSYNC-86 renders with the lock icon
  driven by each node's `visibility`.
- `scope=party`: every `PUBLIC` page in the campaign, from **every**
  player, merged into one forest. Root pages are ordered by owner then
  position so each player's pages stay grouped; there's no `ownerName` in
  the payload today (just `ownerId`) - flag it if Party-Notes needs to
  show whose page is whose.
- `400` if `scope` is missing or isn't `personal`/`party`. `404` if the
  campaign doesn't exist.
- Children at every level are sorted by `position`.
- No WebSocket push for this yet - it's a plain REST fetch. Flag it if
  Party-Notes needs to live-update when another player publishes a page.

---

## 2. Create a page

```
POST /api/{campaignId}/notes?userId={playerId}
body: { "title": "New Page", "parentPageId": null }
```

Used by the "New Page" button (MUSYNC-88). New pages always start
`PRIVATE` with empty content and are appended after any existing siblings
(top-level siblings if `parentPageId` is `null`, otherwise siblings under
that parent).

- `201 Created` with the new page (`children: []`):
  ```json
  { "id": 20, "ownerId": 5, "title": "New Page", "content": "", "parentPageId": null, "position": 2, "visibility": "PRIVATE", "children": [] }
  ```
- `400` if `title` is missing/blank, or if `parentPageId` refers to a page
  you don't own (you can only nest new pages under your own pages).
- `404` if the campaign doesn't exist, or `parentPageId` doesn't exist.

---

## 3. Update a page's title and/or content

```
PUT /api/{campaignId}/notes/{pageId}?userId={playerId}
body: { "title": "Renamed", "content": "..." }
```

Partial update (MUSYNC-90/91): omit (`null`) either field to leave it
unchanged. Send both together, or just one - whichever fits your
autosave/save-button approach. Renaming here is what should update the
page's entry in the tree too (re-fetch the tree, or patch it locally with
the response).

- `200 OK` with the updated page (`children: []`).
- `400` if both fields are omitted, or `title` is present but blank.
- `403` if you don't own this page. `404` if it doesn't exist.
- No optimistic-concurrency/versioning yet - last write wins. Flag it if
  MUSYNC-91's "basic conflict handling" needs more than that.

---

## 4. Move / reorder a page (drag-and-drop)

```
PUT /api/{campaignId}/notes/{pageId}/move?userId={playerId}
body: { "newParentPageId": 9, "newPosition": 2 }
```

Backs MUSYNC-87. `newParentPageId: null` means "move to top level".
`newPosition` is the target index among the new siblings (0-based);
out-of-range values are clamped rather than rejected, so you can always
pass e.g. a very large number to mean "put it last".

- `200 OK` with the moved page (`children: []`).
- `400` if: `newPosition` is missing; `newParentPageId` refers to a page
  you don't own; or the move would nest the page into itself or one of
  its own descendants (cycle guard).
- `403` if you don't own the page being moved.
- `404` if the page or `newParentPageId` doesn't exist.
- `409` if the page is `PUBLIC` and the new parent is not `PUBLIC` - see
  the visibility invariant above. Make the page `PRIVATE` first (section
  5), or drop it at top level / under a `PUBLIC` parent instead.

---

## 5. Set a page's visibility

```
PUT /api/{campaignId}/notes/{pageId}/visibility?userId={playerId}
body: { "visibility": "PUBLIC" }
```

Backs MUSYNC-92. This sets the visibility explicitly (not a blind toggle)
so a slow/duplicate click can't flip it twice - send the value the UI is
switching *to*.

- `200 OK` with the updated page.
- `400` if `visibility` is missing or isn't `PRIVATE`/`PUBLIC`.
- `403` if you don't own the page.
- `404` if the page doesn't exist.
- `409` (the visibility invariant, enforced both ways):
  - Setting `PUBLIC` while the page's parent is `PRIVATE`.
  - Setting `PRIVATE` while the page has any `PUBLIC` direct sub-page.
  In both cases the fix is the same: change the blocking page's
  visibility first (parent to `PUBLIC`, or the public child to `PRIVATE`),
  then retry. Surface the `message` to the player rather than a generic
  error - this is a real, expected state, not a bug.

---

## 6. Delete a page

```
DELETE /api/{campaignId}/notes/{pageId}?userId={playerId}
```

**Chosen sub-page behavior (MUSYNC-79): cascade delete.** Deleting a page
deletes every descendant page too, recursively. There is no "re-parent
the children" option - if that's not what the mockup/UX expects, flag it
now since it's a one-way decision affecting the tree endpoint's shape.

- `204 No Content` on success (nothing in the body).
- `403` if you don't own the page. `404` if it doesn't exist.

---

## 7. Upload an image for a page

```
POST /api/{campaignId}/notes/{pageId}/images?userId={playerId}
Content-Type: multipart/form-data
Body: file (the image, field name "file")
```

Backs the Notes Editor's Phase D (Images). Stores the file on disk under a
generated, opaque filename and returns a stable, publicly-reachable URL —
no `Authorization` header is needed to `GET` that URL back (see section 8
below), since the frontend renders it as a plain `<img src>`.

- `201 Created`: `{ "url": "https://<host>/notes-images/<uuid>.<ext>" }`
- `400` if the file is larger than 5MB, or its declared content type isn't
  one of `image/jpeg`, `image/png`, `image/gif`, `image/webp`.
- `403` if you don't own the page. `404` if the page or campaign doesn't
  exist.
- No DB record is kept per image — the returned URL's filename is the only
  identity a file has. Deleting the page, or removing the image from its
  content, does not delete the stored file; there is no cleanup job yet
  (a known, deliberate gap, not a bug).

---

## 8. Fetch an uploaded image

```
GET /notes-images/{filename}
```

Not under `/api/**` and does **not** require a JWT — a deliberate
exception, not an oversight (see section 7: the frontend needs a plain,
directly-fetchable URL for `<img src>`). Security comes from `filename`
being an unguessable UUID rather than from authentication: anyone who
obtains the URL (e.g. from a page shared in Party-Notes) can view the
image without being re-checked against the note's current visibility.

`filename` must be exactly what a section-7 upload returned. Anything
else — a made-up name, a path-traversal attempt, a well-formed name that
was never actually issued — gets a plain `404`, same as a file that
existed but was somehow removed from disk.
```

---

## Open items for the FE worker to flag back if wrong

1. **Cascade delete.** Deleting a page removes its entire subtree, not
   just the one page. Confirm this matches MUSYNC-88/86's expectations,
   or tell us if re-parenting orphaned children is expected instead.
2. **Content is an opaque string.** The backend does no parsing/validation
   of rich content - confirm your editor's chosen format (Markdown, JSON,
   HTML, ...) round-trips fine as a plain string through create/update.
3. **No `ownerName` in the party tree** - only `ownerId`. Flag it if
   Party-Notes needs to display or group by player name; we'd need to
   either join against the user table or have you resolve it client-side
   from data you already have elsewhere.
4. **Visibility invariant is hard-blocked (409), not auto-cascaded.**
   Making a page public requires its parent to already be public, and
   making a page private is blocked while it has public children -
   nothing is silently made public/private on your behalf. Confirm the
   Private/Public toggle UI (MUSYNC-92) is fine surfacing a `409` message
   in this case rather than expecting the toggle to just work.
5. **No WebSocket push anywhere in this feature** - tree, editor, and
   visibility are all plain REST/poll-on-view. Flag it if Party-Notes
   needs to live-update when another player publishes/edits a page while
   you're looking at the tree.
6. **Position/reorder semantics.** `newPosition` is a plain 0-based index
   among the resulting siblings (clamped if out of range) - confirm this
   is enough for your drag-and-drop library's drop-index calculation, or
   tell us if you need something else (e.g. "insert before/after page X").
7. **No per-viewer authorization on uploaded images (section 8).** Once an
   image's URL is known, it's fetchable by anyone with no auth check
   against the note's current visibility or the requester's identity —
   the same trust model as an unlisted-but-unauthenticated file link.
   Flag it if Party-Notes needs images to be re-checked against page
   visibility on every fetch.
