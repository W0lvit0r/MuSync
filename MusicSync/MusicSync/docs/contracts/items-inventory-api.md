# Items & Inventory API (Backend)

Covers the `[BE]` side of epic **MUSYNC-186 "Inventory - Item Rework"**,
stories `MUSYNC-187` … `MUSYNC-195`:

- `MUSYNC-187`: versioned schema migrations (Flyway, `V1`–`V13`)
- `MUSYNC-188`: `category` / `itemType` split, `Rarity` enum, armor and
  weapon enums
- `MUSYNC-189`: base armor and base weapons (read-only reference data)
- `MUSYNC-190`: item value, attunability, armor/weapon stats and the DM
  item routes
- `MUSYNC-191`: seeded mundane armor, weapons and adventuring gear
- `MUSYNC-192`: actions and passives owned by items
- `MUSYNC-193`: character-based inventory with attunement
- `MUSYNC-194`: generated weapon attacks and the character action list
- `MUSYNC-195`: the character PDF import fills the new inventory

It backs the `[FE]` subtasks `MUSYNC-215` and `MUSYNC-216` (item model, DM
item management, item details), `MUSYNC-222` and `MUSYNC-223` (item
passives and actions UI), `MUSYNC-228` (character-based inventory view
with the attunement toggle) and `MUSYNC-232` (weapon attacks in the
character's action list). Section 8 lists what each of them needs.

This is the one consolidated contract for the epic (`MUSYNC-214`). It also
replaces the separate contract notes planned for `MUSYNC-209` (base
equipment) and `MUSYNC-231` (character actions). Action, Passive and Effect
shapes that did not change are described in `classes-api.md`; this document
only lists what is new or different for items.

## 1. Conventions

- Every `/api/**` route requires the `Authorization: Bearer <jwt>` header
  (checked by `JwtInterceptor`). It does **not** identify the caller.
- The caller is always passed as a `userId` query param. It is required on
  every route in this document, including routes that don't check it
  (`GET /catalog`).
- Errors raised by the services have the body `{"message": "..."}` (400,
  403, 409). **Every 404 in this document has an empty body.**
- Some 400s come from Spring itself, not from the services: a missing
  `userId`, a request body that isn't valid JSON, an unknown enum value in
  a body or query param, a missing `effectType` in an Effect body. Their
  body is Spring's default error object (`timestamp`, `status`, `error`,
  `path`) with **no** `message` field. Don't rely on `message` for those.
- Check order: an unknown `campaignId` is a `404` and is checked before any
  permission check (`403`). The permission check comes next, and only then
  are items, characters, entries, actions etc. looked up (`404`). So a
  non-DM gets `403` even for an item id that doesn't exist. Every error
  table below lists its rows in check order; the first failing check wins.
- **DM** = the campaign's `owner` only, **not** co-owners. Same rule as the
  rest of the API (see `classes-api.md`).
- **Member** = any user in the campaign's user list (owner, co-owners,
  players).
- **Character owner** = the user in the character's `ownerId`.
- A campaign sees **global items** (`campaignId: null`, seeded, read-only)
  plus **its own items**. An item or character of another campaign is
  answered with `404`, as if it didn't exist.
- Every mutation returns the **full refreshed parent** — re-render from the
  response instead of patching local state:
  - `PUT /catalog/{itemId}` and all nine item action/passive/effect routes
    return the full `CatalogItemDTO`.
  - Every inventory mutation (add, remove, move to party, attunement)
    returns the character's **whole inventory** as an array.
  - Exception: `DELETE /catalog/{itemId}` returns `200` with an empty body.
- Creates return `201 Created`: `POST /catalog`, `POST …/actions`,
  `POST …/passives`, `POST …/effects`. **Adding an item to an inventory
  returns `200`**, because it may only raise the quantity of an existing
  stack.
- `value` is in gold pieces with at most 2 decimal places (1 cp = `0.01`).
  `weight` is in pounds.
- Wire names with an `is` prefix: **`isAttunable`** (items) and
  **`isAttack`** (actions). They are spelled exactly like this in every
  response and request body, never `attunable` / `attack`.

## 2. Enums

All enums are sent and received as their constant names (e.g.
`"VERY_RARE"`, not `"Very Rare"`).

| Enum | Values, in order | Used in |
|---|---|---|
| `ItemCategory` | `GENERAL_ITEM`, `ARMOR`, `WEAPON` | `CatalogItemDTO.category`, request `category`, `?category=` |
| `ItemType` | `GEAR`, `MAGIC_ITEMS`, `SPELLSCROLLS`, `INGREDIENTS`, `MISC` | `CatalogItemDTO.itemType` (GENERAL_ITEM only), request `itemType`, `?itemType=` |
| `Rarity` | `COMMON`, `UNCOMMON`, `RARE`, `VERY_RARE`, `LEGENDARY`, `ARTIFACT`, `UNKNOWN`, `VARIES` | `CatalogItemDTO.rarity`, request `rarity` |
| `ArmorType` | see table below | `ArmorStatsDTO.armorType`, `BaseArmorDTO.armorType` |
| `ArmorClassification` | `LIGHT`, `MEDIUM`, `HEAVY`, `SHIELD` | `ArmorStatsDTO.classification`, `BaseArmorDTO.classification` |
| `WeaponType` | see table below | `WeaponStatsDTO.weaponType`, `BaseWeaponDTO.weaponType` |
| `WeaponProperty` | `AMMUNITION`, `FINESSE`, `HEAVY`, `LIGHT`, `LOADING`, `REACH`, `SPECIAL`, `THROWN`, `TWO_HANDED`, `VERSATILE` | weapon `properties` (responses sort them in this order) |
| `WeaponMastery` | `CLEAVE`, `GRAZE`, `NICK`, `PUSH`, `SAP`, `SLOW`, `TOPPLE`, `VEX` | `WeaponStatsDTO.mastery`, `WeaponStatsRequestDTO.mastery`, `BaseWeaponDTO.mastery` |
| `DamageDie` | `NONE`, `D4`, `D6`, `D8`, `D10`, `D12`, `D20` | weapon damages, `versatileDie`, action damages |
| `DamageTypes` | `ACID`, `BLUDGEONING`, `COLD`, `FIRE`, `FORCE`, `LIGHTNING`, `NECROTIC`, `PIERCING`, `POISON`, `PSYCHIC`, `RADIANT`, `SLASHING`, `THUNDER` | weapon damages, action damages |
| `Ability` | `STR`, `DEX`, `CON`, `INT`, `WIS`, `CHA` | armor `ability`, weapon `attackAbility`, action `mainAbility` |
| `ActionSourceType` | `ITEM`, `FEATURE` | `CharacterActionDTO.sourceType` |
| `RegainAt` | `LONG_REST`, `SHORT_REST`, `DAWN`, `NEVER` | `CharacterActionDTO.featureRegainAt` (first time on this document's wire; unchanged from `classes-api.md`) |

`classes-api.md` calls three of these `Die`, `DamageType` and
`MainAbility`. The Java names are `DamageDie`, `DamageTypes` and `Ability`;
the values are the same.

`ArmorType` — constant and D&D Beyond display name (the display name is
sent as `BaseArmorDTO.name` and is the name of the seeded global item):

| Constant | Display name |
|---|---|
| `PADDED` | Padded |
| `LEATHER` | Leather |
| `STUDDED_LEATHER` | Studded Leather |
| `HIDE` | Hide |
| `CHAIN_SHIRT` | Chain Shirt |
| `SCALE_MAIL` | Scale Mail |
| `BREASTPLATE` | Breastplate |
| `HALF_PLATE` | Half Plate |
| `RING_MAIL` | Ring Mail |
| `CHAIN_MAIL` | Chain Mail |
| `SPLINT` | Splint |
| `PLATE` | Plate |
| `SHIELD` | Shield |

`SHIELD` exists in the enum but is not seeded as a base armor and can't be
used for items yet ("shields are not supported yet").

`WeaponType` — constant and D&D Beyond display name (sent as
`BaseWeaponDTO.name`, name of the seeded global item):

| Constant | Display name | Constant | Display name |
|---|---|---|---|
| `CLUB` | Club | `HALBERD` | Halberd |
| `DAGGER` | Dagger | `LANCE` | Lance |
| `GREATCLUB` | Greatclub | `LONGSWORD` | Longsword |
| `HANDAXE` | Handaxe | `MAUL` | Maul |
| `JAVELIN` | Javelin | `MORNINGSTAR` | Morningstar |
| `LIGHT_HAMMER` | Light Hammer | `PIKE` | Pike |
| `MACE` | Mace | `RAPIER` | Rapier |
| `QUARTERSTAFF` | Quarterstaff | `SCIMITAR` | Scimitar |
| `SICKLE` | Sickle | `SHORTSWORD` | Shortsword |
| `SPEAR` | Spear | `TRIDENT` | Trident |
| `CROSSBOW_LIGHT` | Crossbow, Light | `WAR_PICK` | War Pick |
| `DART` | Dart | `WARHAMMER` | Warhammer |
| `SHORTBOW` | Shortbow | `WHIP` | Whip |
| `SLING` | Sling | `BLOWGUN` | Blowgun |
| `BATTLEAXE` | Battleaxe | `CROSSBOW_HAND` | Crossbow, Hand |
| `FLAIL` | Flail | `CROSSBOW_HEAVY` | Crossbow, Heavy |
| `GLAIVE` | Glaive | `LONGBOW` | Longbow |
| `GREATAXE` | Greataxe | `NET` | Net |
| `GREATSWORD` | Greatsword | | |

The enum order is: `CLUB`, `DAGGER`, `GREATCLUB`, `HANDAXE`, `JAVELIN`,
`LIGHT_HAMMER`, `MACE`, `QUARTERSTAFF`, `SICKLE`, `SPEAR`,
`CROSSBOW_LIGHT`, `DART`, `SHORTBOW`, `SLING`, `BATTLEAXE`, `FLAIL`,
`GLAIVE`, `GREATAXE`, `GREATSWORD`, `HALBERD`, `LANCE`, `LONGSWORD`,
`MAUL`, `MORNINGSTAR`, `PIKE`, `RAPIER`, `SCIMITAR`, `SHORTSWORD`,
`TRIDENT`, `WAR_PICK`, `WARHAMMER`, `WHIP`, `BLOWGUN`, `CROSSBOW_HAND`,
`CROSSBOW_HEAVY`, `LONGBOW`, `NET` (simple melee, simple ranged, martial
melee, martial ranged).

Unchanged, see `classes-api.md`: `ActionType`, `TimeUnit` (action
`durationUnit`), `EffectType`, `ModificationTargetType`,
`AdjustableValue`, `ValueSource`, `ModificationType`,
`ConditionEffectMode`, `Conditions`, `SpeedType`, `SenseType`,
`SpellAccessType`.

## 3. Data shapes

All ids in the examples are illustrative. Fields that have no value are
sent as `null`, not left out.

### 3.1 `CatalogItemDTO`

Returned by every catalog and item-ability route and embedded in inventory
entries (and in the PotionCraft DTOs, see route 20).

| Field | Type | Notes |
|---|---|---|
| `id` | number | |
| `name` | string | |
| `description` | string or null | |
| `category` | `ItemCategory` | never changes after creation |
| `itemType` | `ItemType` or null | set only for `GENERAL_ITEM`, always `null` for `ARMOR`/`WEAPON` |
| `rarity` | `Rarity` | |
| `weight` | number or null | pounds |
| `campaignId` | number or null | `null` = global item (read-only) |
| `value` | number or null | gold pieces, 2 decimals |
| `isAttunable` | boolean | |
| `armor` | `ArmorStatsDTO` or null | set only for `ARMOR` |
| `weapon` | `WeaponStatsDTO` or null | set only for `WEAPON` |
| `actions` | `ActionDTO[]` | always present, may be empty; **no guaranteed order** |
| `passives` | `PassiveDTO[]` | always present, may be empty; **no guaranteed order** |

A **GENERAL_ITEM** (campaign homebrew, attunable, with an attunement-only
passive):

```json
{
  "id": 412,
  "name": "Cloak of Protection",
  "description": "You gain a +1 bonus to AC while you wear this cloak.",
  "category": "GENERAL_ITEM",
  "itemType": "MAGIC_ITEMS",
  "rarity": "UNCOMMON",
  "weight": 1.0,
  "campaignId": 1,
  "value": 500.00,
  "isAttunable": true,
  "armor": null,
  "weapon": null,
  "actions": [],
  "passives": [
    {
      "id": 77,
      "name": "Protection",
      "description": "+1 to AC while attuned.",
      "effects": [
        {
          "id": 301,
          "effectType": "MODIFICATION",
          "targetType": "ADJUSTABLE_VALUE",
          "adjustableValue": "ARMOR_CLASS",
          "skillDefinitionId": null,
          "savingThrowAbility": null,
          "speedType": null,
          "senseType": null,
          "type": "BONUS",
          "valueSource": "FLAT",
          "flatValue": 1,
          "sourceAbility": null,
          "label": "Cloak of Protection"
        }
      ],
      "requiresAttunement": true
    }
  ]
}
```

A seeded global gear item looks like this (read-only, `campaignId: null`):

```json
{
  "id": 160,
  "name": "Torch",
  "description": null,
  "category": "GENERAL_ITEM",
  "itemType": "GEAR",
  "rarity": "COMMON",
  "weight": 1.0,
  "campaignId": null,
  "value": 0.01,
  "isAttunable": false,
  "armor": null,
  "weapon": null,
  "actions": [],
  "passives": []
}
```

An **ARMOR** item. `armorType` and `classification` always come from the
base armor the item points to (`baseArmorId`); the other armor values are
the item's own:

```json
{
  "id": 413,
  "name": "Shadowweave Studded Leather",
  "description": "Studded leather stitched with shadow thread.",
  "category": "ARMOR",
  "itemType": null,
  "rarity": "RARE",
  "weight": 13.0,
  "campaignId": 1,
  "value": 45.00,
  "isAttunable": false,
  "armor": {
    "baseArmorId": 3,
    "armorType": "STUDDED_LEATHER",
    "classification": "LIGHT",
    "baseAC": 12,
    "ability": "DEX",
    "maxAbilityBonus": null,
    "flatBonus": 1,
    "strRequirement": null,
    "stealthDisadvantage": false
  },
  "weapon": null,
  "actions": [],
  "passives": []
}
```

`ArmorStatsDTO`: `ability: null` means no ability is added to AC (heavy
armor). `maxAbilityBonus: null` means no cap. `baseAC` and `flatBonus` are
always numbers. `strRequirement: null` means none.

A **WEAPON** item. `weaponType`, `martial` and `ranged` always come from
the base weapon (`baseWeaponId`); the other weapon values are the item's
own. The first action is the **generated weapon attack**
(`weaponAttack: true`), the second one was added by the DM:

```json
{
  "id": 414,
  "name": "Ember Longsword",
  "description": "A longsword that smoulders when drawn.",
  "category": "WEAPON",
  "itemType": null,
  "rarity": "RARE",
  "weight": 3.0,
  "campaignId": 1,
  "value": 15.00,
  "isAttunable": true,
  "armor": null,
  "weapon": {
    "baseWeaponId": 22,
    "weaponType": "LONGSWORD",
    "martial": true,
    "ranged": false,
    "attackAbility": "STR",
    "attackModifier": 1,
    "properties": ["VERSATILE"],
    "normalRange": null,
    "longRange": null,
    "versatileDie": "D10",
    "versatileAmount": 1,
    "damages": [
      { "die": "D8", "amount": 1, "baseDamage": 1, "damageType": "SLASHING" },
      { "die": "D6", "amount": 1, "baseDamage": null, "damageType": "FIRE" }
    ],
    "mastery": "SAP"
  },
  "actions": [
    {
      "id": 900,
      "actionType": "ACTION",
      "isAttack": true,
      "name": "Ember Longsword",
      "description": "Ember Longsword",
      "parentActionId": null,
      "mainAbility": "STR",
      "range": 5,
      "durationAmount": null,
      "durationUnit": null,
      "damages": [
        { "id": 1201, "die": "D8", "amount": 1, "baseDamage": 1, "damageType": "SLASHING" },
        { "id": 1202, "die": "D6", "amount": 1, "baseDamage": null, "damageType": "FIRE" }
      ],
      "requiresAttunement": false,
      "attackModifier": 1,
      "weaponAttack": true
    },
    {
      "id": 901,
      "actionType": "BONUS_ACTION",
      "isAttack": false,
      "name": "Ignite the blade",
      "description": "Ignite the blade",
      "parentActionId": null,
      "mainAbility": null,
      "range": null,
      "durationAmount": null,
      "durationUnit": null,
      "damages": [],
      "requiresAttunement": true,
      "attackModifier": null,
      "weaponAttack": false
    }
  ],
  "passives": []
}
```

`WeaponStatsDTO`: a damage entry means `amount` × `die` + `baseDamage`
(flat, may be `null`) of `damageType` — same field names as the action
`damages` in `classes-api.md`. A weapon has at most two damages; their
order is kept. `damages: []` means no damage (the Net). `normalRange` /
`longRange` are set for ranged and thrown weapons (for a thrown melee
weapon they are its throwing range; its generated attack still has melee
range, see 6.4). `versatileDie` and
`versatileAmount` are either both set or both `null`. `mastery` is `null`
for a weapon with no mastery in the 2024 table (only the Net) — a normal
value, not an error. It is copied from the base weapon once, when the
item is created; a homebrew item may set a different mastery, or clear it
(4.3, 4.4).

### 3.2 `BaseArmorDTO`

`GET /base-armors` returns 12 of these, sorted by `id`:

```json
[
  { "id": 1, "armorType": "PADDED", "name": "Padded", "classification": "LIGHT", "baseAC": 11, "ability": "DEX", "maxAbilityBonus": null, "flatBonus": 0, "strRequirement": null, "stealthDisadvantage": true, "weight": 8.0, "value": 5.00 },
  { "id": 4, "armorType": "HIDE", "name": "Hide", "classification": "MEDIUM", "baseAC": 12, "ability": "DEX", "maxAbilityBonus": 2, "flatBonus": 0, "strRequirement": null, "stealthDisadvantage": false, "weight": 12.0, "value": 10.00 },
  { "id": 10, "armorType": "CHAIN_MAIL", "name": "Chain Mail", "classification": "HEAVY", "baseAC": 16, "ability": null, "maxAbilityBonus": null, "flatBonus": 0, "strRequirement": 13, "stealthDisadvantage": true, "weight": 55.0, "value": 75.00 }
]
```

`name` is the `ArmorType` display name. `weight` and `value` are always
numbers.

### 3.3 `BaseWeaponDTO`

`GET /base-weapons` returns 37 of these, sorted by `id`:

```json
[
  {
    "id": 2, "weaponType": "DAGGER", "name": "Dagger", "martial": false, "ranged": false,
    "damage": { "die": "D4", "amount": 1, "baseDamage": null, "damageType": "PIERCING" },
    "properties": ["FINESSE", "LIGHT", "THROWN"],
    "normalRange": 20, "longRange": 60, "versatileDie": null, "versatileAmount": null,
    "weight": 1.0, "value": 2.00, "mastery": "NICK"
  },
  {
    "id": 33, "weaponType": "BLOWGUN", "name": "Blowgun", "martial": true, "ranged": true,
    "damage": { "die": "NONE", "amount": 0, "baseDamage": 1, "damageType": "PIERCING" },
    "properties": ["AMMUNITION", "LOADING"],
    "normalRange": 25, "longRange": 100, "versatileDie": null, "versatileAmount": null,
    "weight": 1.0, "value": 10.00, "mastery": "VEX"
  },
  {
    "id": 37, "weaponType": "NET", "name": "Net", "martial": true, "ranged": true,
    "damage": null,
    "properties": ["SPECIAL", "THROWN"],
    "normalRange": 5, "longRange": 15, "versatileDie": null, "versatileAmount": null,
    "weight": 3.0, "value": 1.00, "mastery": null
  }
]
```

A base weapon has **one** `damage` object (not a list); `damage: null`
means the weapon deals no damage (only the Net). The Blowgun deals a flat 1
(`die: "NONE"`, `amount: 0`, `baseDamage: 1`). `name` is the `WeaponType`
display name.

`BaseWeaponDTO` exposes the base weapon's `mastery` (`null` only for the
Net). The FE can show "this base weapon's mastery" ahead of creating an
item straight from this route, without needing an item's
`WeaponStatsDTO.mastery` (3.1) as a stand-in.

### 3.4 `InventoryItemDTO`

One inventory entry. Character inventories and the party inventory are
arrays of these, sorted by `id`:

```json
[
  { "id": 30, "campaignId": 1, "userId": 5, "catalogItem": { "id": 160, "name": "Torch", "...": "full CatalogItemDTO" }, "quantity": 9, "characterId": 7, "attuned": false },
  { "id": 31, "campaignId": 1, "userId": 5, "catalogItem": { "id": 414, "name": "Ember Longsword", "...": "full CatalogItemDTO" }, "quantity": 1, "characterId": 7, "attuned": true },
  { "id": 32, "campaignId": 1, "userId": 5, "catalogItem": { "id": 414, "name": "Ember Longsword", "...": "full CatalogItemDTO" }, "quantity": 1, "characterId": 7, "attuned": false }
]
```

- `id` is the **entry id**. Remove, move to party and attunement address
  entries by this id, not by `catalogItem.id`.
- `userId` is the character's owner. Party entries have `userId: 0`.
- `characterId` is `null` for party entries.
- `catalogItem` is the full `CatalogItemDTO`, including `actions` and
  `passives`.
- An item that is **not** attunable has one entry per character with a
  `quantity` (a stack), except a row a background granted (a separate entry
  next to a stack the player bought; adding the item never joins it). An **attunable** item has one entry per copy,
  always with `quantity: 1` — the two Ember Longsword entries above are two
  copies of the same item.
- `attuned` can only be `true` on a character entry of an attunable item.

### 3.5 `InventoryCharacterDTO`

One entry of the inventory view's character picker:

```json
[
  { "characterId": 7, "name": "Ivy", "ownerId": 5, "ownerName": "Anna" },
  { "characterId": 9, "name": "Gordon Tumbleweed", "ownerId": 6, "ownerName": null }
]
```

`name` is the character's name, `ownerName` the owning user's name. Both
can be `null` (a user's name isn't validated on sign-up).

### 3.6 `CharacterActionDTO`

One action a character has, with where it comes from — either an
inventory item or a class Feature (MUSYNC-231):

```json
[
  { "sourceType": "ITEM", "inventoryEntryId": 31, "catalogItemId": 414, "itemName": "Ember Longsword", "featureId": null, "featureName": null, "featureMaxUses": null, "featureRegainAt": null, "classEntryId": null, "className": null, "action": { "id": 900, "isAttack": true, "weaponAttack": true, "...": "full ActionDTO" } },
  { "sourceType": "ITEM", "inventoryEntryId": 31, "catalogItemId": 414, "itemName": "Ember Longsword", "featureId": null, "featureName": null, "featureMaxUses": null, "featureRegainAt": null, "classEntryId": null, "className": null, "action": { "id": 901, "isAttack": false, "requiresAttunement": true, "...": "full ActionDTO" } },
  { "sourceType": "ITEM", "inventoryEntryId": 32, "catalogItemId": 414, "itemName": "Ember Longsword", "featureId": null, "featureName": null, "featureMaxUses": null, "featureRegainAt": null, "classEntryId": null, "className": null, "action": { "id": 900, "isAttack": true, "weaponAttack": true, "...": "full ActionDTO" } },
  { "sourceType": "FEATURE", "inventoryEntryId": null, "catalogItemId": null, "itemName": null, "featureId": 12, "featureName": "Rage", "featureMaxUses": 2, "featureRegainAt": "LONG_REST", "classEntryId": 60, "className": "Barbarian", "action": { "id": 950, "isAttack": false, "weaponAttack": false, "...": "full ActionDTO" } },
  { "sourceType": "FEATURE", "inventoryEntryId": null, "catalogItemId": null, "itemName": null, "featureId": 13, "featureName": "Reckless Attack", "featureMaxUses": null, "featureRegainAt": null, "classEntryId": 60, "className": "Barbarian", "action": { "id": 951, "isAttack": false, "weaponAttack": false, "...": "full ActionDTO" } }
]
```

`sourceType` is `ITEM` or `FEATURE`. Which other fields are set depends on
it — the two sides are mutually exclusive, never both non-null on the same
row:

| Field | Set on `ITEM` | Set on `FEATURE` |
|---|---|---|
| `inventoryEntryId` | the `InventoryItemDTO.id` the action comes from | `null` |
| `catalogItemId` | the item's catalog id | `null` |
| `itemName` | the item's name | `null` |
| `featureId` | `null` | the Feature's id |
| `featureName` | `null` | the Feature's name |
| `featureMaxUses` | `null` | the Feature's max uses, or `null` if it isn't limited-use |
| `featureRegainAt` | `null` | the Feature's regain timing, or `null` if it isn't limited-use |
| `classEntryId` | `null` | the id of the character's class entry (`classes-api.md`'s "class entry") the Feature came through |
| `className` | `null` | the name of the campaign class that owns the Feature |
| `action` | the full `ActionDTO` (3.7) | the full `ActionDTO` (3.7) |

`featureMaxUses` and `featureRegainAt` are both-or-neither: a Feature is
either limited-use (both set, as `Rage` above) or not (both `null`, as
`Reckless Attack` above) — never one without the other. This mirrors the
write-side rule `classes-api.md` already documents for Features.

Rows are per **action**, not per Feature: a Feature with several actions
produces one row per action, and `featureId`, `featureName`,
`featureMaxUses` and `featureRegainAt` (and `classEntryId`/`className`)
repeat identically across all of them — group by `featureId` before
rendering a per-Feature use-counter.

`classEntryId` and `className` identify which of the character's class
entries the Feature came through — the same "class entry" `classes-api.md`
describes. `className` is the **campaign class's** name (`classes-api.md`'s
`ClassDTO.name`), not the character's own parsed class name: the campaign
class is what actually owns the Feature, and it's the only one of the two
names guaranteed non-null on this path.

Entry 32 above isn't attuned, so it has no "Ignite the blade" action.

**Breaking change for existing consumers**: `inventoryEntryId`,
`catalogItemId` and `itemName` were always non-null before FEATURE rows
existed. They are now `null` on any FEATURE row, so a caller that reads
them unconditionally (the frontend's `useCharacterActions`, for example)
must branch on `sourceType` before touching them.

### 3.7 `ActionDTO` and `PassiveDTO` additions

Both DTOs are otherwise unchanged; see `classes-api.md` for all other
fields. The new fields are also present in the Classes API responses.
`name` is the exception: it was added to the shared `ActionDTO` by
`classes-api.md`'s BE-1 change, not by this epic, but is listed here too
since every item action carries it.

| DTO | Field | Type | Meaning |
|---|---|---|---|
| `ActionDTO` | `name` | string | Short display label (BE-1), shared with `classes-api.md`'s `ActionDTO`. **Required on create and edit** — missing or blank is `400` `name is required`. Trimmed server-side on write, max 120 characters, enforced as a clean `400` (`name must be at most 120 characters`) — see `classes-api.md`'s Field rules. For the action a WEAPON item generates (`weaponAttack: true`), `name` always mirrors the item's `name`, is read-only, and updates automatically when the item is renamed (route 6) — see 6.4; that path is exempt from the 120-character validation (a `catalog_items.name` up to 255 characters is legal) and instead **silently truncates** to the first 120 characters rather than rejecting the item write. |
| `ActionDTO` | `requiresAttunement` | boolean | The action only counts while the item's inventory entry is attuned. Always `false` for class Feature actions and for the generated weapon attack. |
| `ActionDTO` | `attackModifier` | number or null | Extra modifier for attack actions. Stored and returned; **not applied to any roll yet**. Always `null` when `isAttack` is `false`. |
| `ActionDTO` | `weaponAttack` | boolean | `true` only for the action a WEAPON item generates from its weapon values. That action is read-only through the item routes. Always `false` for class Feature actions. |
| `PassiveDTO` | `requiresAttunement` | boolean | The passive only counts while the item's inventory entry is attuned. Always `false` for class Feature passives. |

Request bodies (`ActionRequestDTO`, `PassiveRequestDTO`) gain
`requiresAttunement` (boolean) and, for actions, `attackModifier`
(number). See route 8 and route 9.

The generated weapon attack is an attack action (`isAttack: true`) with
**`durationAmount: null` and `durationUnit: null`** (instantaneous). DM-made
attack actions still need a duration (see route 8), so don't assume every
attack has one.

## 4. Request semantics for items (create and update)

`POST /catalog` and `PUT /catalog/{itemId}` take the same body,
`CatalogItemRequestDTO`, with the nested `ArmorStatsRequestDTO` (`armor`)
and `WeaponStatsRequestDTO` (`weapon`).

The request is **merged onto a starting point**, and the merged result is
validated:

- **Create** starts from the base armor/weapon's values (ARMOR/WEAPON) or
  from empty values (GENERAL_ITEM).
- **Update** starts from the item's **current** values. It never re-reads
  the base.

Each field has one of three states:

| Field in the JSON | Effect |
|---|---|
| absent | keep the starting value |
| `null` | **clear** the value — only for the fields marked "clearable" below. For every other field `null` is treated like absent. |
| a value | set it |
| a list (`properties`, `damages`) | **replaces the whole list**; `[]` empties it |

Send only the fields that change on `PUT`. Don't send `null` for a field
you want to keep.

### 4.1 `CatalogItemRequestDTO`

| Field | Type | On create, if absent | On update, if absent | Clearable with `null` |
|---|---|---|---|---|
| `name` | string | 400 `name is required` | keep | no |
| `description` | string | `null` | keep | **yes** |
| `category` | `ItemCategory` | 400 `category is required` | keep. Sending the current value is fine; a different value is a 400 | no |
| `itemType` | `ItemType` | GENERAL_ITEM: 400 `itemType is required for GENERAL_ITEM items`. ARMOR/WEAPON: must stay absent | keep. Only GENERAL_ITEM may send it | no |
| `rarity` | `Rarity` | 400 `rarity is required` (also for ARMOR/WEAPON — the base has no rarity) | keep | no |
| `value` | number | ARMOR/WEAPON: the base's value. GENERAL_ITEM: `null` | keep | **yes** |
| `weight` | number | ARMOR/WEAPON: the base's weight. GENERAL_ITEM: `null` | keep | **yes** |
| `isAttunable` | boolean | `false` | keep (see the 409 rules in route 6) | no |
| `armor` | object | ARMOR: required, with `baseArmorId`. Others: must stay absent | ARMOR: optional. Others: must stay absent | no |
| `weapon` | object | WEAPON: required, with `baseWeaponId`. Others: must stay absent | WEAPON: optional. Others: must stay absent | no |

`value` may be sent as a JSON number (`12.5`); at most 2 decimal places.

### 4.2 `ArmorStatsRequestDTO` (`armor`)

| Field | Type | On create, if absent | On update, if absent | Clearable with `null` |
|---|---|---|---|---|
| `baseArmorId` | number | 400 `baseArmorId is required for ARMOR items` | keep. A **different id only swaps the reference** (see below) | no |
| `baseAC` | number | base value | keep | no |
| `ability` | `Ability` | base value | keep | **yes** (= no ability; also clears `maxAbilityBonus`) |
| `maxAbilityBonus` | number | base value | keep | **yes** (= no cap) |
| `flatBonus` | number | base value (`0`) | keep | no |
| `strRequirement` | number | base value | keep | **yes** |
| `stealthDisadvantage` | boolean | base value | keep | no |

Whenever the merged `ability` is `null`, `maxAbilityBonus` is set to `null`
as well — a cap means nothing without an ability.

### 4.3 `WeaponStatsRequestDTO` (`weapon`)

| Field | Type | On create, if absent | On update, if absent | Clearable with `null` |
|---|---|---|---|---|
| `baseWeaponId` | number | 400 `baseWeaponId is required for WEAPON items` | keep. A **different id only swaps the reference** | no |
| `attackAbility` | `Ability` | `DEX` if the base weapon is ranged, else `STR` (pick `DEX` yourself for a finesse weapon) | keep | no |
| `attackModifier` | number | `0` | keep | no |
| `properties` | `WeaponProperty[]` | base properties | keep | no; a list replaces all properties |
| `normalRange` | number | base value | keep | **yes** |
| `longRange` | number | base value | keep | **yes** |
| `versatileDie` | `DamageDie` | base value | keep | **yes** |
| `versatileAmount` | number | base value | keep | **yes** |
| `mastery` | `WeaponMastery` | base value (`null` for the Net) | keep | **yes** (= no mastery) |
| `damages` | `{die, amount, baseDamage, damageType}[]` | the base damage (one entry, or none for the Net) | keep | no; a list replaces all damages |

In `damages`, `die`, `amount` and `damageType` are required per entry;
`baseDamage` is optional (flat bonus).

### 4.4 Base values and base swaps

- On **create**, the base armor/weapon's values (and its `weight` and
  `value`) are **copied once** into the item, then the request's fields
  are applied on top. Later changes never re-read the base.
- On **update**, sending a different `baseArmorId` / `baseWeaponId`
  **only swaps the reference**. That changes what the response shows as
  `armorType`/`classification` or `weaponType`/`martial`/`ranged`
  (these always come from the current base), but **all other values stay
  as they are unless the same request sends them**. If the FE wants "take
  over the new base's values", it must read them from
  `GET /base-armors` / `GET /base-weapons` and send them explicitly.
- `mastery` follows the same rule as every other weapon value: it is
  copied from the base weapon only **once, on create**. Swapping
  `baseWeaponId` on update does **not** re-copy it, even though the base
  weapon's own mastery is fixed per weapon type — the item keeps whatever
  `mastery` it already had unless the same request also sends `weapon.mastery`.
  Like the other base values, the FE **can** "take over the new base's
  mastery": `GET /base-weapons` returns `mastery` (3.3), so it can be read
  from there and sent explicitly.
- `category` can't change after creation.

### 4.5 Validation messages

All are `400 {"message": "..."}`. Create and update run the checks in the
order below; the first failing check wins. On update, nothing is saved
when a check fails.

Before the merge (`CatalogService` / `CatalogItemValidator`):

| Message | When |
|---|---|
| `category is required` | create without `category` |
| `category can't be changed after an item was created` | update with a `category` different from the item's |
| `armor fields are only allowed for ARMOR items` | `armor` sent for a GENERAL_ITEM or WEAPON |
| `weapon fields are only allowed for WEAPON items` | `weapon` sent for a GENERAL_ITEM or ARMOR |
| `itemType is only allowed for GENERAL_ITEM items` | `itemType` sent for ARMOR or WEAPON |
| `baseArmorId is required for ARMOR items` | create ARMOR without `armor.baseArmorId` |
| `baseWeaponId is required for WEAPON items` | create WEAPON without `weapon.baseWeaponId` |
| `baseArmorId does not exist` | `armor.baseArmorId` isn't a base armor |
| `baseWeaponId does not exist` | `weapon.baseWeaponId` isn't a base weapon |

On update, the two 409 checks of route 6 run between the category/shape
checks and the base lookups.

A GENERAL_ITEM request with both `armor` and `weapon` gets the armor
message; an ARMOR request with both `weapon` and `itemType` gets the weapon
message; a WEAPON request with both `armor` and `itemType` gets the armor
message.

After the merge, on the item as it would be saved (`CatalogItemValidator`):

| Message | When |
|---|---|
| `name is required` | name missing or blank |
| `category is required` | (not reachable through the routes; the service checks earlier) |
| `rarity is required` | no rarity |
| `weight must not be negative` | `weight` < 0 |
| `value must not be negative` | `value` < 0 |
| `value can have at most 2 decimal places` | e.g. `10.555` |
| `value must be less than 100000000` | `value` ≥ 100000000 |
| `itemType is required for GENERAL_ITEM items` | GENERAL_ITEM without `itemType` |
| `armor fields are only allowed for ARMOR items` | safety net, same meaning as above |
| `weapon fields are only allowed for WEAPON items` | safety net, same meaning as above |
| `itemType is only allowed for GENERAL_ITEM items` | safety net, same meaning as above |
| `baseArmorId is required for ARMOR items` | safety net, same meaning as above |
| `shields are not supported yet` | the base armor is a `SHIELD` (none is seeded, so not reachable today) |
| `baseAC must not be negative` | `baseAC` < 0 |
| `maxAbilityBonus must not be negative` | `maxAbilityBonus` < 0 |
| `strRequirement must not be negative` | `strRequirement` < 0 |
| `baseWeaponId is required for WEAPON items` | safety net, same meaning as above |
| `attackAbility is required for WEAPON items` | no attack ability (can't happen through the merge today) |
| `normalRange must not be negative` | `normalRange` < 0 |
| `longRange requires normalRange` | `longRange` set, `normalRange` `null` |
| `longRange must be at least normalRange` | `longRange` < `normalRange` |
| `versatileDie and versatileAmount must be set together` | only one of the two is set (e.g. only one of them was cleared) |
| `versatileAmount must not be negative` | `versatileAmount` < 0 |
| `a weapon can have at most two damages` | more than 2 entries in `damages` |
| `die, amount and damageType are required for every damage` | a damage entry misses one of them |
| `damage amount must not be negative` | a damage `amount` < 0 |

For ARMOR the order of the first three category checks is: `itemType`,
then `weapon`, then `baseArmorId`. For WEAPON: `itemType`, then `armor`,
then `baseWeaponId`. For GENERAL_ITEM: `itemType` required, then `armor`,
then `weapon`.

## 5. Routes

All paths start with `/api`. Every route takes `?userId={callerId}`.

### Base equipment

#### Route 1 — List base armor

```
GET /api/{campaignId}/base-armors?userId={memberId}
```

Who: any member. Read-only; base armor only changes through migrations,
there are no write routes.

`200 OK`: `BaseArmorDTO[]` (3.2), sorted by `id` — the 12 SRD armors, no
shield. The data is the same for every campaign.

| Status | Message | When |
|---|---|---|
| 404 | — | campaign doesn't exist |
| 403 | `only members of this campaign can view base equipment` | caller isn't a member |

#### Route 2 — List base weapons

```
GET /api/{campaignId}/base-weapons?userId={memberId}
```

Who: any member. Read-only.

`200 OK`: `BaseWeaponDTO[]` (3.3), sorted by `id` — the 37 SRD weapons.

| Status | Message | When |
|---|---|---|
| 404 | — | campaign doesn't exist |
| 403 | `only members of this campaign can view base equipment` | caller isn't a member |

### Catalog

#### Route 3 — List catalog items

```
GET /api/{campaignId}/catalog?userId={userId}[&category={ItemCategory}][&itemType={ItemType}]
```

Who: **not checked** (same as before the epic). `userId` must be present
but isn't used. The campaign isn't checked either: an unknown `campaignId`
returns the global items only.

`200 OK`: `CatalogItemDTO[]` (3.1) — all global items plus this campaign's
items, with their stats, actions and passives. **No guaranteed order**;
sort on the client.

- `category` and `itemType` are optional and combine with AND.
- `itemType` only matches GENERAL_ITEMs, so `?category=ARMOR&itemType=GEAR`
  returns `[]`.
- Old `category` values like `GEAR` are now `itemType` values:
  `?category=GEAR` is a 400 (see section 7).

| Status | Message | When |
|---|---|---|
| 400 | Spring default body | `userId` missing, or `category` / `itemType` isn't a valid enum value |

#### Route 4 — Get one item

```
GET /api/{campaignId}/catalog/{itemId}?userId={memberId}
```

Who: any member.

`200 OK`: `CatalogItemDTO` (3.1). Works for global items and for this
campaign's items.

| Status | Message | When |
|---|---|---|
| 404 | — | campaign doesn't exist |
| 403 | `only members of this campaign can view its items` | caller isn't a member |
| 404 | — | item doesn't exist, or belongs to another campaign |

#### Route 5 — Create an item

```
POST /api/{campaignId}/catalog?userId={dmId}
body: CatalogItemRequestDTO (section 4)
```

Who: the DM. The new item belongs to this campaign.

Examples:

```json
{ "name": "Cloak of Protection", "description": "…", "category": "GENERAL_ITEM", "itemType": "MAGIC_ITEMS", "rarity": "UNCOMMON", "value": 500, "weight": 1, "isAttunable": true }
```

```json
{ "name": "Shadowweave Studded Leather", "category": "ARMOR", "rarity": "RARE", "armor": { "baseArmorId": 3, "flatBonus": 1 } }
```

```json
{ "name": "Ember Longsword", "category": "WEAPON", "rarity": "RARE", "isAttunable": true,
  "weapon": { "baseWeaponId": 22, "attackModifier": 1,
              "damages": [ { "die": "D8", "amount": 1, "baseDamage": 1, "damageType": "SLASHING" },
                           { "die": "D6", "amount": 1, "damageType": "FIRE" } ] } }
```

`201 Created`: the new `CatalogItemDTO`. A WEAPON item already contains its
generated weapon attack in `actions`.

| Status | Message | When |
|---|---|---|
| 404 | — | campaign doesn't exist |
| 403 | `only the campaign's DM can manage catalog items` | caller isn't the DM |
| 400 | `category is required` and the other messages of 4.5 | invalid request, in the order of 4.5 |

#### Route 6 — Update an item

```
PUT /api/{campaignId}/catalog/{itemId}?userId={dmId}
body: CatalogItemRequestDTO (section 4) — only the fields that change
```

Who: the DM. Only this campaign's items; global items are read-only.

Examples:

```json
{ "description": null, "value": 12.5 }
```

```json
{ "armor": { "ability": null } }
```

```json
{ "weapon": { "baseWeaponId": 26, "properties": ["FINESSE"], "attackAbility": "DEX" } }
```

`200 OK`: the updated `CatalogItemDTO`. For a WEAPON item the generated
weapon attack is updated to the new values in the same request (see 6.4).

| Status | Message | When |
|---|---|---|
| 404 | — | campaign doesn't exist |
| 403 | `only the campaign's DM can manage catalog items` | caller isn't the DM |
| 404 | — | item doesn't exist, or belongs to another campaign |
| 403 | `global items can't be changed` | item is global (`campaignId: null`) |
| 400 | `category can't be changed after an item was created` | `category` differs from the item's |
| 400 | `armor fields are only allowed for ARMOR items` / `weapon fields are only allowed for WEAPON items` / `itemType is only allowed for GENERAL_ITEM items` | request part doesn't fit the item's category |
| 409 | `isAttunable can't change while the item is in an inventory; remove it from every inventory first` | `isAttunable` differs from the current value and any inventory entry (character or party) holds the item |
| 409 | `isAttunable can't be switched off while the item has attunement-only actions or passives` | `isAttunable: false` on an attunable item that has an action or passive with `requiresAttunement: true` |
| 400 | `baseArmorId does not exist` / `baseWeaponId does not exist` | the new base id isn't known |
| 400 | any post-merge message of 4.5 | merged item is invalid; nothing is saved |

Sending `isAttunable` with the item's current value is not a change and
never causes a 409.

#### Route 7 — Delete an item

```
DELETE /api/{campaignId}/catalog/{itemId}?userId={dmId}
```

Who: the DM. Only this campaign's items.

`200 OK` with **no body**. The item's stats, actions, passives and effects
are deleted with it.

| Status | Message | When |
|---|---|---|
| 404 | — | campaign doesn't exist |
| 403 | `only the campaign's DM can manage catalog items` | caller isn't the DM |
| 404 | — | item doesn't exist, or belongs to another campaign |
| 403 | `global items can't be deleted` | item is global |
| 409 | `this item is still used by an inventory, an ingredient holding or a recipe; remove it there first` | any character or party inventory entry, PotionCraft ingredient holding, recipe result or recipe ingredient still references the item |

### Item actions, passives and effects

Nine routes under `/api/{campaignId}/catalog/{itemId}/…`, same body shapes
as the class Feature routes in `classes-api.md` (routes 7–9 there), plus
`requiresAttunement` and `attackModifier`. Who: the DM, and only for this
campaign's items. Every route answers with the **full refreshed
`CatalogItemDTO`**.

Every one of the nine routes starts with these checks:

| Status | Message | When |
|---|---|---|
| 404 | — | campaign doesn't exist |
| 403 | `only the campaign's DM can manage item actions and passives` | caller isn't the DM |
| 404 | — | item doesn't exist, or belongs to another campaign |
| 403 | `global items can't be changed` | item is global |

(For the two effect routes with `{effectType}` in the path, the
`effectType` checks come right after the DM check, before the item lookup —
see route 10.)

#### Route 8 — Add / edit / remove an item action

```
POST   /api/{campaignId}/catalog/{itemId}/actions?userId={dmId}
PUT    /api/{campaignId}/catalog/{itemId}/actions/{actionId}?userId={dmId}
DELETE /api/{campaignId}/catalog/{itemId}/actions/{actionId}?userId={dmId}
```

Body (POST and PUT):

```json
{ "actionType": "BONUS_ACTION", "isAttack": false, "name": "Ignite the blade", "description": "Ignite the blade", "requiresAttunement": true }
```

```json
{
  "actionType": "ACTION",
  "isAttack": true,
  "name": "Fire Bolt from the hilt",
  "description": "Fire Bolt from the hilt",
  "parentActionId": null,
  "mainAbility": "DEX",
  "range": 30,
  "durationAmount": 1,
  "durationUnit": "ROUNDS",
  "damages": [{ "die": "D10", "amount": 1, "baseDamage": null, "damageType": "FIRE" }],
  "attackModifier": 2,
  "requiresAttunement": false
}
```

- `201 Created` (POST) / `200 OK` (PUT, DELETE): the full `CatalogItemDTO`.
- **PUT replaces the whole action**, like the class route. It is **not**
  tri-state: an absent `requiresAttunement` becomes `false`, an absent
  `attackModifier` becomes `null`. Always send the full action.
- `requiresAttunement: true` is only allowed when the item has
  `isAttunable: true`.
- `attackModifier` is only allowed when `isAttack` is `true`.
- The **generated weapon attack** (`weaponAttack: true`) can't be edited
  or deleted here. Change the weapon values through route 6 instead.
- Deleting an action that has sub-actions keeps them; they become
  top-level actions (`parentActionId: null`).

Errors after the common checks:

| Status | Message | When |
|---|---|---|
| 404 | — | PUT/DELETE: `actionId` isn't an action of this item |
| 400 | `the weapon attack is generated from the weapon's stats and can't be edited or removed` | PUT/DELETE on the generated weapon attack |
| 400 | `actionType is required` | POST/PUT |
| 400 | `description is required` | missing or blank |
| 400 | `name is required` | missing or blank |
| 400 | `mainAbility is required when isAttack is true` | |
| 400 | `range is required when isAttack is true` | missing or negative |
| 400 | `durationAmount is required when isAttack is true` | missing or < 1 |
| 400 | `durationUnit is required when isAttack is true` | |
| 400 | `an action can have at most two Damages` | |
| 400 | `die is required for every Damage` | |
| 400 | `amount is required for every Damage` | missing or negative |
| 400 | `damageType is required for every Damage` | |
| 400 | `attack-only fields (mainAbility, range, duration, damages, attackModifier) must be omitted when isAttack is false` | any of them sent (non-empty `damages`) with `isAttack` false/absent |
| 400 | `requiresAttunement is only allowed on attunable items` | `requiresAttunement: true` on an item with `isAttunable: false` |
| 400 | `an action with existing sub-actions cannot be marked as an attack` | PUT only |
| 400 | `an action with existing sub-actions cannot itself become a sub-action` | PUT only, with a `parentActionId` |
| 400 | `an action cannot be its own parent` | PUT only |
| 404 | — | `parentActionId` doesn't exist at all |
| 400 | `parentAction must belong to the same item` | parent is an action of another item or of a class Feature |
| 400 | `parentAction cannot itself be a sub-action (max 1 level deep)` | |
| 400 | `parentAction cannot be an attack action` | parent has `isAttack: true` (this includes the weapon attack) |

#### Route 9 — Add / edit / remove an item passive

```
POST   /api/{campaignId}/catalog/{itemId}/passives?userId={dmId}
PUT    /api/{campaignId}/catalog/{itemId}/passives/{passiveId}?userId={dmId}
DELETE /api/{campaignId}/catalog/{itemId}/passives/{passiveId}?userId={dmId}
```

Body (POST and PUT):

```json
{ "name": "Protection", "description": "+1 to AC while attuned.", "requiresAttunement": true }
```

- `201 Created` (POST) / `200 OK` (PUT, DELETE): the full `CatalogItemDTO`.
- PUT replaces `name`, `description` and `requiresAttunement`; an absent
  `requiresAttunement` becomes `false`. The passive's effects are kept.
- `effects` must be absent or `[]`; manage effects through route 10.
- Deleting a passive deletes its effects.

Errors after the common checks:

| Status | Message | When |
|---|---|---|
| 404 | — | PUT/DELETE: `passiveId` isn't a passive of this item |
| 400 | `name is required` | POST/PUT, missing or blank |
| 400 | `description is required` | POST/PUT, missing or blank |
| 400 | `effects must be managed through the /effects routes, not embedded in the Passive body` | non-empty `effects` |
| 400 | `requiresAttunement is only allowed on attunable items` | `requiresAttunement: true` on an item with `isAttunable: false` |

#### Route 10 — Add / edit / remove an effect of an item passive

```
POST   /api/{campaignId}/catalog/{itemId}/passives/{passiveId}/effects?userId={dmId}
PUT    /api/{campaignId}/catalog/{itemId}/passives/{passiveId}/effects/{effectType}/{effectId}?userId={dmId}
DELETE /api/{campaignId}/catalog/{itemId}/passives/{passiveId}/effects/{effectType}/{effectId}?userId={dmId}
```

Bodies, `{effectType}` path rules and field rules are exactly those of the
class routes (`classes-api.md`, route 9 and "Field rules"). Effects have no
attunement flag of their own; they follow their passive's
`requiresAttunement`. A `SpellEffect`'s spell must be global or belong to
the item's campaign.

- `201 Created` (POST) / `200 OK` (PUT, DELETE): the full `CatalogItemDTO`.

Errors, in order. For PUT/DELETE the `{effectType}` checks run **before**
the item lookup:

| Status | Message | When |
|---|---|---|
| 404 | — | campaign doesn't exist |
| 403 | `only the campaign's DM can manage item actions and passives` | caller isn't the DM |
| 400 | `effectType must be one of MODIFICATION, CONDITION, SPELL, PROFICIENCY` | PUT/DELETE: unknown `{effectType}` in the path |
| 400 | `effectType in the URL must match effectType in the request body` | PUT: path and body disagree |
| 404 | — | item doesn't exist, or belongs to another campaign |
| 403 | `global items can't be changed` | item is global |
| 404 | — | `passiveId` isn't a passive of this item |
| 404 | — | PUT/DELETE: no effect of that type with `effectId` on this passive |
| 400 | `effectType is required` | POST: body has no known effect type (a missing `effectType` is usually rejected by Spring first, see Conventions) |
| 400 | `targetType is required` | Modification |
| 400 | `exactly one of adjustableValue, skillDefinitionId, savingThrowAbility, speedType, senseType must be set` | Modification |
| 400 | `the set target-slot field must match targetType` | Modification |
| 400 | `type is required` | Modification |
| 400 | `valueSource is required` | Modification |
| 400 | `flatValue is required when valueSource is FLAT` | Modification |
| 400 | `sourceAbility must be omitted when valueSource is FLAT` | Modification |
| 400 | `sourceAbility is required when valueSource is ABILITY_MODIFIER` | Modification |
| 400 | `flatValue must be omitted when valueSource is ABILITY_MODIFIER` | Modification |
| 400 | `flatValue and sourceAbility must be omitted when valueSource is PROFICIENCY_BONUS` | Modification |
| 400 | `label is required` | Modification |
| 400 | `skillDefinitionId does not exist` | Modification with `targetType: "SKILL"` |
| 400 | `condition is required` | Condition |
| 400 | `mode is required` | Condition |
| 400 | `spellId is required` | Spell |
| 400 | `spellId does not exist` | Spell |
| 400 | `spellId is not accessible in this campaign` | Spell of another campaign |
| 400 | `accessType is required` | Spell |
| 400 | `maxUses is required when accessType is LIMITED` | Spell, missing or < 1 |
| 400 | `regainAt is required when accessType is LIMITED` | Spell |
| 400 | `maxUses and regainAt must be omitted when accessType is PERMANENT` | Spell |

### Character inventory

#### Route 11 — Character picker

```
GET /api/{campaignId}/inventory/characters?userId={memberId}
```

Who: any member.

`200 OK`: `InventoryCharacterDTO[]` (3.5), sorted by `characterId`.

- The DM gets **every** character of the campaign.
- Everyone else (co-owners included) gets only **their own** characters.
  An empty array is a normal answer.

| Status | Message | When |
|---|---|---|
| 404 | — | campaign doesn't exist |
| 403 | `only members of this campaign can view its inventories` | caller isn't a member |

#### Route 12 — Get a character's inventory

```
GET /api/{campaignId}/characters/{characterId}/inventory?userId={ownerOrDmId}
```

Who: the character's owner or the DM.

`200 OK`: `InventoryItemDTO[]` (3.4), sorted by entry `id`. Empty array if
the character holds nothing.

| Status | Message | When |
|---|---|---|
| 404 | — | campaign doesn't exist |
| 404 | — | character doesn't exist, or belongs to another campaign |
| 403 | `only the character's owner or the campaign's DM can view this inventory` | caller is neither |

#### Route 13 — Add an item to a character's inventory

```
POST /api/{campaignId}/characters/{characterId}/inventory?userId={ownerOrDmId}
body: { "catalogItemId": 160, "quantity": 5 }
```

Who: the character's owner or the DM. The item must be global or belong to
this campaign.

`200 OK` (not 201): the character's whole inventory, `InventoryItemDTO[]`.

- Item **not attunable**: the quantity is added to the character's stack
  of that item; the stack is created if needed.
- Item **attunable**: `quantity` new entries are created, each with
  `quantity: 1` and `attuned: false`. At most **20** copies per request.

| Status | Message | When |
|---|---|---|
| 404 | — | campaign doesn't exist |
| 404 | — | character doesn't exist, or belongs to another campaign |
| 403 | `only the character's owner or the campaign's DM can add items to this inventory` | caller is neither |
| 400 | `catalogItemId is required` | |
| 400 | `quantity must be at least 1` | missing or < 1 |
| 404 | — | item doesn't exist, or belongs to another campaign |
| 400 | `at most 20 copies of an attunable item can be added at once` | attunable item and `quantity` > 20 |

#### Route 14 — Remove pieces of an entry

```
POST /api/{campaignId}/characters/{characterId}/inventory/{entryId}/remove?userId={dmId}
body: { "quantity": 2 }
```

Who: **the DM only**.

`200 OK`: the character's whole inventory. When the entry's quantity
reaches 0 the entry is deleted — an attuned copy frees its attunement slot.

| Status | Message | When |
|---|---|---|
| 404 | — | campaign doesn't exist |
| 404 | — | character doesn't exist, or belongs to another campaign |
| 403 | `only the campaign's DM can remove items from a character's inventory` | caller isn't the DM |
| 400 | `quantity must be at least 1` | missing or < 1 |
| 404 | — | `entryId` isn't an entry of this character |
| 409 | `insufficient quantity held` | `quantity` > the entry's quantity |

#### Route 15 — Move pieces of an entry to the party inventory

```
POST /api/{campaignId}/characters/{characterId}/inventory/{entryId}/move-to-party?userId={ownerId}
body: { "quantity": 3 }
```

Who: **the character's owner only** (the DM can't, unless the DM owns the
character).

`200 OK`: the character's whole inventory (not the party inventory —
reload route 17 if it is on screen).

- Stack entry: `quantity` pieces leave the stack (the entry is deleted at
  0) and are added to the party's stack of that item.
- Copy of an attunable item: the entry itself moves to the party (same
  entry id, `characterId` becomes `null`, `userId` becomes `0`) and is
  **no longer attuned**. Send `quantity: 1`. A larger quantity is not a
  400: it is the 409 `insufficient quantity held` below, because a copy
  holds only 1.

| Status | Message | When |
|---|---|---|
| 404 | — | campaign doesn't exist |
| 404 | — | character doesn't exist, or belongs to another campaign |
| 403 | `only the character's owner can move items to the party inventory` | caller isn't the owner |
| 400 | `quantity must be at least 1` | missing or < 1 |
| 404 | — | `entryId` isn't an entry of this character |
| 409 | `insufficient quantity held` | `quantity` > the entry's quantity (for a copy: > 1) |

#### Route 16 — Attune / unattune an entry

```
PUT /api/{campaignId}/characters/{characterId}/inventory/{entryId}/attunement?userId={ownerOrDmId}
body: { "attuned": true }
```

Who: the character's owner or the DM.

`200 OK`: the character's whole inventory.

- A character can have at most **3** attuned entries.
- `attuned: true` on an entry that is already attuned changes nothing and
  returns 200 (no limit check).
- `attuned: false` always works, also on an entry that isn't attuned.
- Parallel requests for the same character are serialized, so two
  requests can't both take the last slot.

| Status | Message | When |
|---|---|---|
| 404 | — | campaign doesn't exist |
| 404 | — | character doesn't exist, or belongs to another campaign |
| 403 | `only the character's owner or the campaign's DM can change attunement` | caller is neither |
| 400 | `attuned is required` | `attuned` missing or `null` |
| 404 | — | entry doesn't exist, or belongs to another campaign |
| 400 | `party inventory entries can't be attuned` | the entry is a party entry of this campaign |
| 404 | — | the entry belongs to another character |
| 400 | `this item can't be attuned` | `attuned: true` and the item has `isAttunable: false` |
| 409 | `A character can be attuned to at most 3 items.` | `attuned: true` and the character already has 3 attuned entries |

#### Route 17 — Get the party inventory

```
GET /api/{campaignId}/party-inventory?userId={memberId}
```

Who: any member.

`200 OK`: `InventoryItemDTO[]` (3.4), sorted by entry `id`. Party entries
have `characterId: null`, `userId: 0` and `attuned: false`. Stackable items
have one stack per character, except a background's row, which is its own
entry; copies of attunable items are separate entries.

There are no routes to add to, remove from or take out of the party
inventory. Items get there through route 15 and through PotionCraft.

| Status | Message | When |
|---|---|---|
| 404 | — | campaign doesn't exist |
| 403 | `only members of this campaign can view the party inventory` | caller isn't a member |

### Character actions

#### Route 18 — List a character's actions

```
GET /api/{campaignId}/characters/{characterId}/actions?userId={ownerOrDmId}
```

Who: the character's owner or the DM (the same rule as reading the
inventory) — **unchanged by MUSYNC-231's FEATURE rows below.** The
player-facing Battle-View never needs the classes API (`classes-api.md`'s
DM-only routes are for the DM-Space class-tree screens); this route is the
only, character-scoped, permission-checked view onto it that Battle-View
needs.

`200 OK`: `CharacterActionDTO[]` (3.6). Item rows come first, then Feature
rows (MUSYNC-231):

- Item rows: entries are processed in entry-id order. Within one entry the
  weapon attack comes first, then the item's other actions by action id.
- **One set of actions per entry**: a stack of five daggers gives one
  Dagger attack; two copies of an attunable sword give two sets.
- An action with `requiresAttunement: true` is only listed while its entry
  is attuned. Re-fetch after route 16.
- Sub-actions are listed too, in the same flat list; use
  `action.parentActionId` to nest them.
- Passives are not part of this list. Party entries never contribute.
- Feature rows: grouped by character class entry (the same "class entry"
  `classes-api.md` describes), in class-entry-id order — group the rows by
  `classEntryId` (3.6) to reconstruct this, and use `className` to label
  each group; a multiclassed character has one group per linked class.
  Within one class entry, Features are ordered by Feature level then
  Feature id, and a Feature's own actions by action id.
- **Which Features a character gets**: the Features of the class entry's
  linked campaign class whose `level` is `<= that class entry's own
  level`, applied **per class entry** — a multiclassed character is
  filtered against each class's own level independently, never a combined
  or highest level.
- A class entry with **no campaign class linked** yet, or with a **`level`
  the PDF import couldn't parse (`null`)**, contributes no Feature rows.
  Both are normal states, not errors — most freshly imported characters
  will show no Feature rows until their class entry is linked (see
  `classes-api.md`'s class-create back-link). The `null`-level case is
  deliberate: guessing level 1 would silently grant abilities the
  character may not actually have.

| Status | Message | When |
|---|---|---|
| 404 | — | campaign doesn't exist |
| 404 | — | character doesn't exist, or belongs to another campaign |
| 403 | `only the character's owner or the campaign's DM can view this character's actions` | caller is neither |

### Other routes whose behavior changed

#### Route 19 — Class Feature actions and passives

```
POST/PUT /api/{campaignId}/classes/{classId}/features/{featureId}/actions[/{actionId}]
POST/PUT /api/{campaignId}/classes/{classId}/features/{featureId}/passives[/{passiveId}]
```

Paths and bodies as in `classes-api.md`, with these changes:

- Responses now carry `requiresAttunement` (always `false`),
  `attackModifier` and `weaponAttack` (always `false`) on every action,
  and `requiresAttunement` (always `false`) on every passive.
- `attackModifier` is accepted on class attack actions and stored.
- `requiresAttunement: true` is rejected:

| Status | Message | When |
|---|---|---|
| 400 | `requiresAttunement is only allowed on item actions` | class action body with `requiresAttunement: true` |
| 400 | `requiresAttunement is only allowed on item passives` | class passive body with `requiresAttunement: true` |
| 400 | `attack-only fields (mainAbility, range, duration, damages, attackModifier) must be omitted when isAttack is false` | text changed: it now also names `attackModifier` |

#### Route 20 — PotionCraft

```
GET /api/potioncraft/{campaignId}/ingredients?userId={playerId}
```

The route and its parameters are unchanged; it has **no** `category` or
`itemType` query param. Internally the ingredient filter now uses
`itemType = INGREDIENTS` (before: `category = INGREDIENTS`).

Every PotionCraft DTO that embeds an item now embeds the new
`CatalogItemDTO` (3.1): `PlayerIngredientDTO.catalogItem`,
`RecipeDTO.itemResult`, `RecipeIngredientDTO.catalogItem`,
`BrewRollResponseDTO.resultItem`, `TeamUpRollResponseDTO.resultItem`. So
an ingredient now reads `"category": "GENERAL_ITEM", "itemType":
"INGREDIENTS"` and its `rarity` is an enum.

Team-up brewing reads and fills the party inventory's **stacks** only. It
adds its result to the party's stack of the result item even if that item
were attunable (no copies are created); recipes produce potions today, so
this is an edge case (6.8).

#### Route 21 — Character PDF import


```
POST /api/{campaignId}/characters?userId={playerId}
Content-Type: multipart/form-data, field "file"
```

Route, permissions and response are as in `character-sheet-api.md`. New:
the import now also fills the new character's **inventory** in the same
transaction (details in 6.7). The response (`CharacterDTO`) doesn't contain
the inventory; load it with route 12.

- `items` and `attunedItems` on the character now hold **only the rows
  that could not be matched** to a catalog item (same text format as
  before: `"<name> x<qty> (<weight>)"`, rows joined with `"; "`).
- `manualReview` / `manualReviewReason` may carry the new item notes
  (6.7).

## 6. Behavior notes

### 6.1 Stacking

- An inventory entry is either a **stack** (item not attunable, one entry
  per character and item, any quantity) or a **copy** (item attunable, one
  entry per piece, always quantity 1).
- Whether an entry is a stack is fixed when it is created. It can't go
  stale, because `isAttunable` can't change while any inventory holds the
  item (route 6, 409).
- Adding an attunable item creates `quantity` copies, at most 20 per
  request. Add more in several requests if needed.
- The party inventory follows the same rule: moved stacks merge into the
  party's stack, moved copies stay separate entries.
- Changes to one character's inventory (routes 13–16) run one after
  another: the character row is locked for the whole request. Two parallel
  adds of an item the character doesn't hold yet end in **one** stack with
  both quantities.

### 6.2 Attunement

- Only character entries of attunable items can be attuned; at most 3 per
  character (409 `A character can be attuned to at most 3 items.`). The
  API doesn't send the count or the limit: count the entries with
  `attuned: true` in route 12's response ("x/3 attuned").
- The character row is locked during every change to the character's
  inventory (routes 13–16), so the limit holds under parallel requests and
  a parallel attunement change can't undo a move to the party or a removal.
- Moving an attuned copy to the party un-attunes it. Removing it (route 14)
  deletes it, which frees the slot.
- Party entries can't be attuned (400); another character's entry is a
  404.
- Attunement decides which `requiresAttunement` actions route 18 lists.
  Passives with `requiresAttunement` are stored and returned but are not
  applied to characters yet.

### 6.3 Global items are read-only

Items with `campaignId: null` (the seeds below, plus the items the dev
seeders create in local databases) can be listed, read and added to inventories by everyone, but PUT,
DELETE and all nine action/passive/effect routes answer `403` (`global
items can't be changed` / `global items can't be deleted`). Show them
without edit controls. A DM who wants a variant creates a campaign item.

### 6.4 Generated weapon attack

Every WEAPON item owns exactly one action with `weaponAttack: true`. It is
created when the item is created and updated on every item update (route
6), in the same request. The seeded weapons (and any weapon item that has
none) get theirs from a job that runs on every server start, so every
weapon has one.

Its values always mirror the item:

| Action field | Value |
|---|---|
| `actionType` | `ACTION` |
| `isAttack` | `true` |
| `name` | the item's `name` |
| `description` | the item's `name` |
| `parentActionId` | `null` |
| `mainAbility` | `weapon.attackAbility` |
| `attackModifier` | `weapon.attackModifier` |
| `range` | base weapon **ranged** (`weapon.ranged: true`): `weapon.normalRange` (5 if it was cleared). Base weapon **melee**: 10 with the `REACH` property, else 5 — also for thrown melee weapons (a Dagger gets 5, not its throwing range 20) |
| `durationAmount`, `durationUnit` | `null` (instantaneous) |
| `damages` | copies of `weapon.damages` (their ids change on every item update) |
| `requiresAttunement` | `false` |

- Its `name` (like its `description`) always equals the item's current
  `name`, is read-only, and updates automatically the moment the item is
  renamed through route 6 — there's no way to set it independently.
- It can't be edited or deleted through route 8 (400 `the weapon attack
  is generated from the weapon's stats and can't be edited or removed`).
  Change the weapon values instead.
- It can't be a parent action (it is an attack).
- Versatile damage does not get its own action; read `weapon.versatileDie`
  / `versatileAmount` from the item if you need it.
- Throwing doesn't get its own action either: the attack of a thrown
  melee weapon (Dagger, Handaxe, Javelin, Light Hammer, Spear, Trident) is
  its melee attack. Read the throwing range from `weapon.normalRange` /
  `longRange` if you need it.
- The DM can add further actions (including other attacks) to a weapon;
  those have `weaponAttack: false` and are editable.

### 6.5 `requiresAttunement` in the character action list

Route 18 hides an item action with `requiresAttunement: true` unless the
inventory entry it comes from is attuned. The weapon attack never requires
attunement, so it is listed for every weapon entry, attuned or not.

### 6.6 Seeded mundane items

These global items exist in every environment (Flyway `V8`, `V9`):

- **12 armors** and **37 weapons** (`V8`): one global item per base armor
  and base weapon, `rarity: COMMON`, `description: null`,
  `isAttunable: false`, values copied from the base. Each weapon has its
  generated attack.
- **137 general items** (`V9`), all `GENERAL_ITEM`, `rarity: COMMON`,
  `isAttunable: false`, `description: null`: 96 adventuring gear items
  (including `Potion of Healing` with `itemType: MAGIC_ITEMS`; everything
  else is `GEAR`), 4 ammunition items (`Arrows`, `Blowgun Needles`,
  `Crossbow Bolts`, `Sling Bullets` — one item per piece, so "Crossbow
  Bolts x20" is a stack of 20) and 37 tools, kits, gaming sets and
  instruments. Equipment packs, mounts and vehicles are not seeded.
- Weapon mastery (`V15`) was added after the 37 seeded weapon items
  already existed. `V16` completed the copy that `V15` couldn't do at seed
  time: it back-filled `item_weapon_stats.mastery` from the base weapon
  for every row that was still `NULL`, so the 37 seeded weapon items (and
  any other WEAPON item that existed before `V15` ran) now have
  `weapon.mastery` set. That was a one-time completion, not an ongoing
  link — from here on, an item's `mastery` only changes if a request
  sends `weapon.mastery` explicitly (an update doesn't re-copy it from the
  base, see 4.4).
- All names follow **D&D Beyond (2014)** exactly (e.g. `Crossbow, Light`,
  `Rations (1 day)`, `Thieves' Tools`), because the PDF import matches by
  name.
- The 12 base armors and 37 base weapons themselves come from `V5`/`V6`.
  There is no shield.

### 6.7 Character PDF import


When a character is imported (route 21), its equipment is turned into
inventory entries right after the character is saved, in the same
transaction.

**Matching.** Each row's name (trimmed) is compared **exactly and
case-insensitively** with the names of all items the campaign sees: global
items and the campaign's own items (items without a name are ignored).
When a campaign item and a global item
have the same name, the campaign item wins; among items of the same kind,
the one with the lowest id wins. There is no fuzzy matching.

**Quantity.** The row's quantity text as a whole number; blank, unparsable
(including numbers above 2147483647) or less than 1 counts as 1.

**Equipment rows** (`Eq Name…`), in row order:

- Not matched → kept for the character's `items` text.
- Matched item that is **not attunable** → one stack per item; the
  quantities of duplicate rows are **summed** (two `Torch` rows with
  quantities 5 and 4 → one `Torch` stack of 9). A sum above 2147483647
  stays at 2147483647.
- Matched **attunable** item → one entry (quantity 1) per copy; the row's
  quantity is the number of copies, but **at most 20 per row** (the limit
  of route 13). A row with a larger quantity adds 20 copies and its name
  goes into the "more than 20 copies" note. Two such rows of the same item
  add 20 copies each.

**Attuned rows** (`Attuned Name…`), in row order (D&D Beyond lists attuned
items in the equipment rows too):

- Not matched → kept for the character's `attunedItems` text.
- Matched but **not attunable** → nothing is attuned; the name goes into
  the "not attunable" note.
- Once **3** rows were attuned, every further matched attunable row goes
  into the "more than 3" note.
- Otherwise the first not-yet-attuned copy of that item created from the
  equipment rows is attuned. If there is none, a new copy (quantity 1) is
  created and attuned. So an attuned row only creates a copy when the
  equipment rows didn't already provide an unattuned one — the usual
  "listed in both lists" case never produces a second copy.

**What stays in the text fields.** Afterwards `items` holds only the
unmatched equipment rows and `attunedItems` only the unmatched attuned
rows (same text format as before). Both are empty when every row matched.

**Manual-review notes.** Each note is appended to `manualReviewReason`
(separated by `"; "`, earlier notes are kept) and sets
`manualReview: true`. They are added in this order, each at most once:

| Note | When |
|---|---|
| `1 item could not be matched to the item catalog — see Items.` | exactly one unmatched row |
| `<n> items could not be matched to the item catalog — see Items.` | n > 1 unmatched rows |
| `Listed as attuned but not attunable: <names joined with ', '>` | at least one matched attuned row whose item isn't attunable |
| `More than 3 attuned items — not attuned: <names joined with ', '>` | more than 3 matched attunable attuned rows |
| `More than 20 copies of an attunable item — only 20 added: <names joined with ', '>` | at least one matched equipment row of an attunable item has a quantity above 20 |

The unmatched count is: unmatched equipment rows **plus** unmatched
attuned rows whose name isn't also among the unmatched equipment rows (so
an attuned item that D&D Beyond lists twice is counted once). The names in
the three other notes are the row names as written in the PDF (trimmed),
in row order. In the "more than 20 copies" note each name appears once
(rows whose names differ only in case count as one name; the first
spelling is used).

Magic and homebrew items only match when the campaign has an item with
exactly that name (apart from `Potion of Healing`, the seeds are mundane
items), so expect the "could
not be matched" note on most real imports.

### 6.8 Known limitations

1. `GET /catalog` has no permission or campaign check (unchanged from
   before the epic).
2. `GET /catalog` and an item's `actions` / `passives` have no guaranteed
   order. Sort by `id` (and put `weaponAttack: true` first) on the client.
3. `attackModifier` is stored but not applied to any roll yet.
4. Item passives and `requiresAttunement` passives are not applied to
   characters yet (no AC or other value changes). Route 18 lists actions
   only (item actions and, since MUSYNC-231, class Feature actions) — no
   passives of either kind.
5. Shields are not supported (no base armor, validation message exists).
6. Inventory rows of users who had **no character** in the campaign when
   the data was migrated (`V12`) were left without a character. No route
   shows them anymore, and no route can remove them. They still count as
   "the item is in an inventory": deleting such an item gives the 409 of
   route 7, and changing its `isAttunable` gives the first 409 of route 6.
   Users with several characters had their rows moved to their oldest
   character, and that character was flagged for manual review with this
   note:
   `Inventory was migrated from the user to this character — check whether items belong to another character.`
7. Deleting a character deletes its inventory entries (database cascade).
8. Team-up brewing (route 20) always adds its result to a party **stack**,
   even if the result item were attunable; such a party entry would have a
   quantity above 1 instead of one entry per copy. Recipes produce potions
   today, so this is an edge case.
9. No Feature uses are tracked (MUSYNC-231). `featureMaxUses` says how many
   hexagons to draw for a limited-use Feature; nothing in this API says how
   many are currently spent, and there is no route to spend or reset one.
   This is deliberate, not an oversight to design around.

## 7. Breaking changes

An FE build from before this epic breaks on the following. BE and FE have
to be deployed together; there is no compatibility layer.

1. **`category` was split into `category` + `itemType`.**
   - Old `ItemCategory`: `GEAR`, `MAGIC_ITEMS`, `SPELLSCROLLS`,
     `INGREDIENTS`, `MISC`.
   - New `ItemCategory`: `GENERAL_ITEM`, `ARMOR`, `WEAPON`. The old values
     are now `ItemType` and are sent in `itemType`.
   - Existing items were migrated to `category: "GENERAL_ITEM"` with
     `itemType` = their old category.
   - Filters: `GET /catalog?category=GEAR` is now a 400; use
     `?itemType=GEAR` (optionally with `category=GENERAL_ITEM`).
2. **`rarity` is an enum**, not free text: `"COMMON"`, `"VERY_RARE"`, not
   `"Common"`, `"Very Rare"`. Existing values were mapped (trimmed, spaces
   to underscores, case ignored); anything else, including `null`, became
   `"UNKNOWN"`. Requests must send an enum name, and `rarity` is required
   when creating an item.
3. **`CatalogItemDTO` gained fields** (`itemType`, `value`, `isAttunable`,
   `armor`, `weapon`, `actions`, `passives`). Additive, but the meaning of
   `category` and the type of `rarity` changed (1, 2).
4. **Catalog create changed** (`POST /api/{campaignId}/catalog`):
   - Body: the old `CreateCatalogItemRequestDTO`
     `{name, description, category, rarity, weight}` (rarity as text) is
     replaced by `CatalogItemRequestDTO` (section 4). Old
     `{"name": "Rope", "category": "GEAR", "rarity": "Common", "weight": 10}`
     becomes
     `{"name": "Rope", "category": "GENERAL_ITEM", "itemType": "GEAR", "rarity": "COMMON", "weight": 10}`.
   - Status `200` → **`201`**.
   - 403 text `only the campaign's DM can create catalog items` →
     `only the campaign's DM can manage catalog items`.
   - The campaign/DM checks now run before body validation.
5. **User-based inventory routes were removed** (`InventoryController`):

   | Removed | Use instead |
   |---|---|
   | `GET /api/{campaignId}/inventory/{targetUserId}` | route 12 `GET /api/{campaignId}/characters/{characterId}/inventory` |
   | `GET /api/{campaignId}/inventory/0` (party) | route 17 `GET /api/{campaignId}/party-inventory` |
   | `POST /api/{campaignId}/inventory/{targetUserId}/items` `{catalogItemId, quantity}` | route 13 `POST /api/{campaignId}/characters/{characterId}/inventory` (same body) |
   | `POST /api/{campaignId}/inventory/{targetUserId}/items/remove` `{catalogItemId, quantity}` | route 14 `POST /api/{campaignId}/characters/{characterId}/inventory/{entryId}/remove` `{quantity}` |
   | `PUT /api/{campaignId}/inventory/{targetUserId}/items/{catalogItemId}` `{quantity}` | route 15 `POST /api/{campaignId}/characters/{characterId}/inventory/{entryId}/move-to-party` `{quantity}` |

   New: route 11 (character picker), route 16 (attunement).
6. **Removed DTOs:** `CreateCatalogItemRequestDTO`,
   `RemoveInventoryItemRequestDTO` (`{catalogItemId, quantity}`),
   `MoveToPartyRequestDTO` (`{quantity}`). New request DTOs:
   `CatalogItemRequestDTO` (+ `ArmorStatsRequestDTO`,
   `WeaponStatsRequestDTO`), `InventoryQuantityRequestDTO` (`{quantity}`,
   for remove and move), `AttunementRequestDTO` (`{attuned}`).
   `AddInventoryItemRequestDTO` is unchanged.
7. **Inventory entries are addressed by entry id** (`InventoryItemDTO.id`)
   instead of `catalogItemId`, and inventories belong to a **character**
   instead of a user. One item can appear in several entries (copies of an
   attunable item), so `catalogItem.id` is no longer unique within an
   inventory.
8. **Inventory mutation responses changed.** Add, remove and move now all
   return the character's whole inventory (array). Before: add returned the
   single entry, remove returned the entry or an empty body, move returned
   the party entry.
9. **Inventory errors changed.** Removing from an entry that isn't there is
   now `404` (was `409 insufficient quantity held`). The 403 texts are new
   (see routes 12–16). The old 400s about the party inventory (`cannot add
   items directly to the party inventory` etc.) are gone; the party
   inventory simply has no write routes.
10. **`InventoryItemDTO` gained `characterId` and `attuned`.** `userId` is
    now the character's owner (`0` for party entries).
11. **Class action 400 text** for attack-only fields now also names
    `attackModifier` (route 19). `ActionDTO`/`PassiveDTO` gained fields
    (additive).
12. No query params or JSON fields were renamed. `category` kept its name
    but has new values; `itemType` is a new query param and field.
13. **`CharacterActionDTO.sourceType` gained `FEATURE`** (MUSYNC-231,
    route 18): `inventoryEntryId`, `catalogItemId` and `itemName`, always
    present before, are now `null` on any FEATURE row. A consumer that
    reads them unconditionally — the frontend's `useCharacterActions` —
    must branch on `sourceType` first. See 3.6.

## 8. FE checklist

### MUSYNC-215, MUSYNC-216 — item model, DM item management, item details

Routes: 3 (list, `category` / `itemType` filters), 4 (details), 5, 6, 7
(DM), 1 and 2 (base values for the armor/weapon form).

- Model: `category` (`GENERAL_ITEM`/`ARMOR`/`WEAPON`), `itemType` (only for
  GENERAL_ITEM), `rarity` enum, `value` (gp, 2 decimals), `weight`,
  **`isAttunable`**, `armor` / `weapon` (3.1).
- The form picks the base from routes 1/2 and sends only
  `baseArmorId` / `baseWeaponId` plus the fields the DM changed. On create
  the server fills the rest from the base; `rarity` is still required.
- **Tri-state PUT** (section 4): leave out unchanged fields; send `null`
  only to clear `description`, `value`, `weight`, `armor.ability`,
  `armor.maxAbilityBonus`, `armor.strRequirement`, `weapon.normalRange`,
  `weapon.longRange`, `weapon.versatileDie`, `weapon.versatileAmount`,
  `weapon.mastery`. `properties` and `damages` replace the whole list.
- Changing the base on PUT only changes the reference. If the form shows
  "values from the new base", send them explicitly.
- Don't offer a category change on edit (400).
- Hide edit/delete for global items (`campaignId: null`, 403).
- Show these 409 texts to the DM as they are:
  - `isAttunable can't change while the item is in an inventory; remove it from every inventory first`
  - `isAttunable can't be switched off while the item has attunement-only actions or passives`
  - `this item is still used by an inventory, an ingredient holding or a recipe; remove it there first`
- Show the 400 `message` next to the form (section 4.5); some 400s from
  Spring have no `message` (Conventions).
- `POST /catalog` returns 201; `DELETE` returns 200 with no body.
- Item details: `armorType`/`classification` and
  `weaponType`/`martial`/`ranged` come from the base; display names are in
  routes 1/2 (`name`) or in the tables of section 2.
- Sort catalog lists on the client (no server order).

### MUSYNC-222, MUSYNC-223 — item passives and actions UI

Routes: 8, 9, 10 (DM, campaign items only).

- Same forms as the class Feature UI; the wire name is **`isAttack`**.
- Show the `requiresAttunement` toggle only when the item has
  `isAttunable: true` (otherwise 400 `requiresAttunement is only allowed on
  attunable items`).
- **PUT is a full replacement**, not tri-state: always send
  `requiresAttunement` and, for attacks, `attackModifier`, or they are
  reset to `false` / `null`.
- `attackModifier` only for attacks (400 otherwise).
- Actions with `weaponAttack: true` are read-only: no edit/delete buttons
  (400 `the weapon attack is generated from the weapon's stats and can't be
  edited or removed`). Show a hint that it follows the weapon values.
- The generated attack has no duration (`durationAmount`/`durationUnit`
  `null`); a DM-made attack needs one.
- Every response is the full `CatalogItemDTO`; replace the item in state.
- Effect PUT/DELETE need `{effectType}` in the path, matching the body.
- Switching `isAttunable` off on the item fails with 409 while any action
  or passive has `requiresAttunement: true`; show the text.

### MUSYNC-228 — character-based inventory view with attunement toggle

Routes: 11 (picker), 12 (inventory), 13 (add: owner/DM), 14 (remove: DM
only), 15 (move to party: owner only), 16 (attunement: owner/DM), 17
(party inventory: members), 3 (item picker for add).

- Address entries by `InventoryItemDTO.id`, never by `catalogItem.id`.
- Attunable items come as one entry per copy (`quantity: 1`); group them
  visually if wanted, but act on single entries.
- Show the attunement toggle only when `catalogItem.isAttunable` is
  `true` and the entry has a `characterId`.
- **"x/3 attuned"**: count entries with `attuned: true` in route 12's
  response; the limit (3) is not sent by the API. On 409 show
  `A character can be attuned to at most 3 items.`
- Add returns **200** (not 201). For attunable items at most 20 copies per
  request (400 `at most 20 copies of an attunable item can be added at
  once`).
- Remove/move errors: 409 `insufficient quantity held`. For a copy, move
  with `quantity: 1`.
- Moving an attuned copy to the party un-attunes it; reload route 17 after
  a move (the response is the character's inventory).
- Hide remove for non-DMs and move-to-party for non-owners (403
  otherwise).
- All mutations return the whole inventory; replace the list.
- A player's picker lists only their own characters; an empty list means
  "no character yet".

### MUSYNC-232 — weapon attacks in the character's action list

Route: 18 (owner/DM).

- Each item row: `sourceType` (`ITEM`), `inventoryEntryId`,
  `catalogItemId`, `itemName`, `action` (full `ActionDTO`, wire name
  `isAttack`). `featureId`/`featureName`/`featureMaxUses`/
  `featureRegainAt`/`classEntryId`/`className` are `null` on these rows.
- The weapon attack has `weaponAttack: true`, `mainAbility`,
  `attackModifier` (display only, not applied to rolls yet), `range`,
  `damages`, and **no duration**.
- Versatile damage is not a separate action; take it from the item's
  `weapon.versatileDie` / `versatileAmount` if the UI shows it.
- Throwing is not a separate action either: a Dagger's attack has
  `range: 5`; its throwing range is the item's `weapon.normalRange` /
  `longRange`.
- One set per entry: a stack of 5 daggers shows one Dagger attack.
- Actions with `requiresAttunement: true` appear only while their entry is
  attuned — re-fetch route 18 after toggling attunement or changing the
  inventory.
- Sub-actions are in the same list; nest them by `parentActionId`.
- Class Feature actions are now in this list too (`sourceType: "FEATURE"`,
  MUSYNC-231) — see 3.6 for their fields and Route 18 for the
  per-class-entry filtering and ordering rules. This is the breaking
  change in 7.13: branch on `sourceType` before reading the item-side
  fields.
