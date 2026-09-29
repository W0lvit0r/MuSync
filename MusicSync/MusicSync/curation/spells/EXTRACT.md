# Spell extraction instructions (both curation passes)

You turn D&D 5e SRD spell text into the MuSync spell model. Another,
independent extractor does the same job on the same spells. A script
compares the two field by field, and a human reviews every disagreement.
So **accuracy matters more than completeness**. When the text doesn't
settle a field, mark it `unsure` instead of guessing.

## Rules

- Work **only from the spell text in your input file.** Do not open any
  other file under `curation/`, the seed file
  (`musicsync-server/src/main/resources/seed/srd-spells.json`), the Open5e
  snapshot, or any other extractor's output. Do not look anything up on the
  web. Your independence is the point of the exercise.
- Use the enum names below **exactly**.
- Every non-null, non-empty value needs a short **evidence** quote copied
  from the spell text: a few words, not a paragraph. A value that follows
  from a stated default (for example `ritual: false` when the text has no
  ritual tag) may use evidence `null`.
- **Never approximate** what the model can't express. Leave it empty or
  null, and explain it in `curationNote`.
- **A null upcast column means "unchanged", never 0.**

## Enums

- `school`: ABJURATION, CONJURATION, DIVINATION, ENCHANTMENT, EVOCATION, ILLUSION, NECROMANCY, TRANSMUTATION
- `castingTime`: ACTION, BONUS_ACTION, REACTION, MINUTE, HOUR
- `rangeType`: SELF, TOUCH, SIGHT, UNLIMITED, RANGED
- `areaOfEffectShape`: NONE, CONE, CUBE, CYLINDER, LINE, SPHERE
- `durationUnit`: INSTANTANEOUS, ROUND, MINUTE, HOUR, DAY, UNTIL_DISPELLED
- `die` / `dieType`: D4, D6, D8, D10, D12, D20
- `damageType`: ACID, BLUDGEONING, COLD, FIRE, FORCE, LIGHTNING, NECROTIC, PIERCING, POISON, PSYCHIC, RADIANT, SLASHING, THUNDER, HEALING
- `valueSource`: FLAT, ABILITY_MODIFIER, PROFICIENCY_BONUS
- `saveAbility` / `abilityRef`: STR, DEX, CON, INT, WIS, CHA

## Fields

Names, descriptions and material text are copied verbatim by a script.
**Do not output them.** Extract these fields:

| Field | Type | Convention |
|---|---|---|
| `level` | int 0–9 | 0 = cantrip |
| `school` | enum | |
| `castingTime` + `castingTimeAmount` | enum + int | "1 action" → ACTION, 1. "10 minutes" → MINUTE, 10. "8 hours" → HOUR, 8. "1 reaction" → REACTION, 1. |
| `rangeType` + `rangeFeet` | enum + int or null | RANGED needs `rangeFeet` (1 mile = 5280). SELF, TOUCH, SIGHT and UNLIMITED have `rangeFeet: null`. "Self (15-foot cone)" → SELF plus the cone in the area fields. |
| `areaOfEffectShape` + `areaOfEffectSize` + `areaOfEffectSize2` | enum + int or null + int or null | Only when the spell itself creates a shaped area. Size is the main dimension: sphere or cylinder radius, cone or line length, cube side. Size2 is a cylinder's height or a line's width. Otherwise NONE, null, null. A wall, or a spell whose area is described some other way, is NONE plus a `curationNote`. |
| `verbalComponent` / `somaticComponent` / `materialComponent` | boolean | |
| `concentration` | boolean | |
| `ritual` | boolean | |
| `duration` + `durationUnit` | int + enum | "Instantaneous" → 0, INSTANTANEOUS. "Until dispelled" → 0, UNTIL_DISPELLED. "Concentration, up to 1 minute" → 1, MINUTE. "Special" → `unsure`, with a note. |
| `attackRoll` | boolean | true only if the spell makes a spell attack. |
| `saveAbility` | enum or null | The ability the target saves with. A spell can have an attack roll and a save; keep both. |
| `targetCount` | int or null | Only when the text states a number of targets. null when not stated, or when the spell hits an area. |
| `damages` | array of rows | See below. `[]` when the spell deals no damage and heals nothing. |
| `upcastRows` | array of rows | See below. `[]` when nothing changes at higher levels. |
| `curationNote` | string or null | **Required** whenever the text says something you deliberately didn't capture. |

### Damage rows

`{ "die", "amount", "baseDamage", "damageType", "valueSource", "abilityRef", "castQuantity" }`

- **Base row:** `valueSource: FLAT`. `die` and `amount` (the number of dice)
  describe the damage **at the spell's own level** (for a cantrip, at
  character level 1). `baseDamage` is a flat number added to the dice, or
  null. `castQuantity` is how many times the damage is dealt per casting
  (for example 3 rays), and defaults to 1.
- **Bonus rows:** `valueSource: ABILITY_MODIFIER` with `abilityRef`, or
  `PROFICIENCY_BONUS`, with `die: null, amount: 0`. "Your spellcasting
  ability modifier" names no fixed ability, so **do not add a row for it**.
  Say so in `curationNote`.
- **Healing:** `damageType: HEALING`.
- **A chosen damage type** (the caster picks one): keep the dice, set
  `damageType: null`, and explain it in `curationNote`.
- **Never sum alternatives.** "Acid, cold, fire, or lightning damage" means
  one of them, not all of them.
- Separate damage instances (for example an initial hit and damage at the
  end of the target's next turn) are separate rows. Ongoing or conditional
  damage that the row shape can't express faithfully belongs in
  `curationNote`, not in a row.

### Upcast rows

`{ "level", "dieAmount", "dieType", "flatDamage", "quantityOfCasts", "targetCount", "duration", "durationUnit", "areaSize", "concentration" }`

- `level` is the **slot level** for a levelled spell (legal: spell level +
  1 to 9) or the **character level** for a cantrip (legal: 2–20).
- Every column holds the **full value at that level, not an increment**.
  Example: 8d6 at 3rd level, "+1d6 per slot level above 3rd" → level 4 has
  `dieAmount: 9`, level 5 has 10, and so on up to 9.
- A row **carries forward**: it applies from its level until a later row.
  So write rows only at the levels where something changes. A cantrip that
  improves at levels 5, 11 and 17 has three rows.
- A column that doesn't change is **null**, never 0.
- No two rows share a level. A 9th-level spell has no rows.
- `dieAmount` and `dieType` scale the **base damage row**. Anything else
  that scales (a second damage row, healing that isn't the base row, hit
  points, number of creatures created) is `curationNote`, unless it fits
  `targetCount`, `duration`/`durationUnit`, `areaSize` or `quantityOfCasts`.

## Output

Write **one JSON file** to the output path you were given. Its shape:

```json
{
  "batch": "batch-01",
  "spells": [
    {
      "sourceKey": "srd_acid-arrow",
      "fields": {
        "level":        { "value": 2, "evidence": "2nd-level evocation", "unsure": false },
        "saveAbility":  { "value": null, "evidence": null, "unsure": false },
        "damages":      { "value": [ { "die": "D4", "amount": 4, "baseDamage": null, "damageType": "ACID", "valueSource": "FLAT", "abilityRef": null, "castQuantity": 1 } ],
                          "evidence": "4d4 acid damage immediately", "unsure": false },
        "curationNote": { "value": "...", "evidence": null, "unsure": false }
      }
    }
  ]
}
```

- `fields` has **every** field from the table, each as
  `{ value, evidence, unsure }`. That's 22 keys: `level`, `school`,
  `castingTime`, `castingTimeAmount`, `rangeType`, `rangeFeet`,
  `areaOfEffectShape`, `areaOfEffectSize`, `areaOfEffectSize2`,
  `verbalComponent`, `somaticComponent`, `materialComponent`,
  `concentration`, `ritual`, `duration`, `durationUnit`, `attackRoll`,
  `saveAbility`, `targetCount`, `damages`, `upcastRows`, `curationNote`,
  plus nothing else.
- `unsure: true` means you're not confident in `value`. Still give your
  best value, and give your reason in `curationNote`.
- Every spell in your input appears exactly once, in input order.
- Your final message is only: the output path and the number of spells
  written.
