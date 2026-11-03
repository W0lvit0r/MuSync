# Background curation report

Seed: `musicsync-server/src/main/resources/seed/srd-backgrounds.json`, version 1.

## Entries

| Background | Source | Status |
|---|---|---|
| Acolyte | SRD 5.1 (Open5e snapshot, CC-BY-4.0) | seeded |
| The other 12 PHB backgrounds | authored (PHB 2014 mechanics, own text; `input/backgrounds.json`, `"srd": false`) | waiting for the owner's approval (`review-phb-12.md`, `preview/srd-backgrounds.preview.json`); a later seed version |

## Corrections to the source

- Acolyte's description: the snapshot lost a dash ("a cleric performing sacred rites is not..."). Restored through `corrections` in `input/backgrounds.json`; the build fails if the source text changes.

## Gear items added

Prayer Book, Prayer Wheel, Incense, Vestments. They were missing from the V9 gear catalogue. The book lists no price or weight for them, so both are empty. The other 12 backgrounds bring their own missing items with them.

## Not modelled

Suggested characteristics (personality traits, ideals, bonds, flaws), a non-goal of the design.
