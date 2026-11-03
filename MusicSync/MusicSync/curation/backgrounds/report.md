# Background curation report

Seed: `musicsync-server/src/main/resources/seed/srd-backgrounds.json`, version 2.

## Entries

| Background | Source | Status |
|---|---|---|
| Acolyte | SRD 5.1 (Open5e snapshot, CC-BY-4.0) | seeded (version 2 changes only its curation note's spelling) |
| The other 12 PHB backgrounds | authored (PHB 2014 mechanics, own text; `input/backgrounds.json`, `"srd": false`) | owner-approved (`review-phb-12.md`), seeded in version 2 |

## Corrections to the source

- Acolyte's description: the snapshot lost a dash ("a cleric performing sacred rites is not..."). Restored through `corrections` in `input/backgrounds.json`; the build fails if the source text changes.

## Gear items added

Version 1: Prayer Book, Prayer Wheel, Incense, Vestments (Acolyte). Version 2: the 14 items the other 12 backgrounds name that V9 lacks (listed in `review-phb-12.md`). The book lists no price or weight for any of them, so both are empty.

## Tools

The vehicles (Folk Hero and Soldier: land; Sailor: water) and all four gaming sets (Criminal, Noble, Soldier) are modeled: `ToolProficiency` gained `VEHICLES_LAND`, `VEHICLES_WATER`, `DRAGONCHESS_SET` and `THREE_DRAGON_ANTE_SET` (migration V45) before the version 2 build.

## Not modeled

Suggested characteristics (personality traits, ideals, bonds, flaws), a non-goal of the design. Every feature is text only; Sailor's "or roll a random trinket" alternative is not offered.
