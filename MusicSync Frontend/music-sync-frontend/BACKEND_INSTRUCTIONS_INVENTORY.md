# Backend Instructions: Inventory System

## Overview

REST API under `/api/{campaignId}/...` for a per-campaign inventory system: each player has their own inventory, the campaign has one shared Party Inventory, and a per-campaign item catalog (global items + campaign-private homebrew) backs both.

Authentication is JWT Bearer (same as existing endpoints) — it only proves you're logged in, not who you are. Every endpoint additionally takes the acting user's id as a **`userId` query parameter**, exactly like every other MuSync endpoint. There is no server-side identity resolution from the token.

All ids (`campaignId`, `userId`, `catalogItemId`, item row ids) are **numbers (Long)**, not UUIDs — this differs from the previous draft of this doc.

---

## Data Model

### `CatalogItemDTO`

| Field | Type | Notes |
|---|---|---|
| `id` | Long | |
| `name` | String | |
| `description` | String? | Optional |
| `category` | Enum | `GEAR`, `MAGIC_ITEMS`, `SPELLSCROLLS`, `INGREDIENTS`, `MISC` |
| `rarity` | String? | Optional, e.g. `"Common"`, `"Rare"`, `"Legendary"` |
| `weight` | Double? | Optional |
| `campaignId` | Long? | `null` = visible to every campaign (pre-seeded items). Set = private homebrew, visible only to that campaign. |

### `InventoryItemDTO`

| Field | Type | Notes |
|---|---|---|
| `id` | Long | |
| `campaignId` | Long | |
| `userId` | Long | **`0` means this row belongs to the Party Inventory**, not a player. Never a real user id. |
| `catalogItem` | CatalogItemDTO | Nested, not just an id |
| `quantity` | Integer | >= 1 (a row is deleted, not left at 0) |

---

## Endpoints

### 1. Get a player's inventory, or the Party Inventory

```
GET /api/{campaignId}/inventory/{targetUserId}?userId={requesterId}
Authorization: Bearer <jwt>

Response 200: InventoryItemDTO[]
```

- `targetUserId = 0` → the campaign's **Party Inventory**. Any campaign member may fetch this.
- `targetUserId` = a real user id → that player's own inventory. Only the campaign's DM (`campaign.owner`) or that player themselves (`requesterId == targetUserId`) may fetch it — anyone else gets **403**.
- Unknown `campaignId` → **404**.

### 2. Get the item catalog

```
GET /api/{campaignId}/catalog?userId={requesterId}&category={optional}
Authorization: Bearer <jwt>

Response 200: CatalogItemDTO[]
```

Returns every global item plus this campaign's own homebrew items. `category` is optional and matches the enum above. Open to any requester.

### 3. Create a catalog item (DM only)

```
POST /api/{campaignId}/catalog?userId={requesterId}
Authorization: Bearer <jwt>
Content-Type: application/json

Body:
{
  "name": "string (required)",
  "description": "string (optional)",
  "category": "GEAR | MAGIC_ITEMS | SPELLSCROLLS | INGREDIENTS | MISC (required)",
  "rarity": "string (optional)",
  "weight": 3.0 (optional)
}

Response 200: CatalogItemDTO (campaignId set to this campaign)
Response 400: {"message": "..."} if name or category missing
Response 403: {"message": "..."} if requester isn't the campaign's DM
```

### 4. Add an item to a player's inventory (DM, or the player themselves)

```
POST /api/{campaignId}/inventory/{targetUserId}/items?userId={requesterId}
Authorization: Bearer <jwt>
Content-Type: application/json

Body:
{
  "catalogItemId": 1,
  "quantity": 1
}

Response 200: InventoryItemDTO (the updated/created row — quantity is cumulative, not overwritten)
Response 400: if targetUserId is 0 (can't add directly to the party this way), or catalogItemId/quantity missing/invalid
Response 403: if requester isn't the campaign's DM and isn't targetUserId themselves
Response 404: if the campaign or the catalog item doesn't exist
```

A player may add any campaign-visible catalog item (global or that
campaign's homebrew — same set `GET /catalog` returns) to their own
inventory this way; there's no DM-approval step.

### 5. Remove an item from a player's inventory (DM only)

```
POST /api/{campaignId}/inventory/{targetUserId}/items/remove?userId={requesterId}
Authorization: Bearer <jwt>
Content-Type: application/json

Body:
{
  "catalogItemId": 1,
  "quantity": 1
}

Response 200: InventoryItemDTO (if quantity remains) or 200 with empty body (if the row was fully removed)
Response 400: if targetUserId is 0, or catalogItemId/quantity missing/invalid
Response 403: if requester isn't the campaign's DM
Response 409: {"message": "insufficient quantity held"} if quantity exceeds what's held
```

### 6. Move an item into the Party Inventory (self-service — any player, on their own inventory)

```
PUT /api/{campaignId}/inventory/{targetUserId}/items/{catalogItemId}?userId={requesterId}
Authorization: Bearer <jwt>
Content-Type: application/json

Body:
{
  "quantity": 1
}

Response 200: InventoryItemDTO (the resulting Party Inventory row, userId = 0)
Response 400: if targetUserId is 0, or quantity missing/invalid
Response 403: if requesterId != targetUserId (you can only move your own items)
Response 409: {"message": "insufficient quantity held"} if quantity exceeds what's held
```

`targetUserId` in the path must equal `userId` in the query — this action always moves out of the requester's own inventory into the party pool. There's no player-to-player transfer and no DM-initiated move in this version.

---

## Notes

- **Ids are Long, not UUID.** The earlier draft of this doc said UUID; that was wrong.
- **No general "set quantity" endpoint** — add/remove only take deltas, not absolute values.
- **DM-only checks are not real security.** The whole backend trusts the `userId` query param as-is; a malicious client could lie about who it is. This matches the rest of the app today.
- **PotionCraft**: unaffected by this feature. It has its own interim ingredient-holding table (see PotionCraft's own docs) and does not consume the Inventory endpoints above.
