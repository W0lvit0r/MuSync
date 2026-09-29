# Curation report: pass1-opus vs pass2-fable

13 of 315 fields flagged (batch-01).

## Acid Splash (`srd_acid-splash`)
- note A: Targets one creature, or two creatures within 5 feet of each other; targetCount set to the maximum of 2 (unsure).
- note B: targetCount 2 is the maximum: the text offers one creature, or two creatures within 5 feet of each other. Marked unsure because the model has no notion of a conditional second target.
- **targetCount**: marked unsure
  - A: `2` (unsure) — "choose two creatures within range that are within 5 feet of each other"
  - B: `2` (unsure) — "choose two creatures within range that are within 5 feet of each other"

## Alarm (`srd_alarm`)
- note A: Wards a door, a window, or an area no larger than a 20-foot cube (an upper bound, not a created shaped area), so area left as NONE (unsure; could be read as CUBE 20). Designated creatures don't trigger it; mental alarm works within 1 mile, audible alarm is a hand bell for 10 seconds within 60 feet.
- note B: Area marked unsure: the warded area is only one of three target options (a door, a window, or an area no larger than a 20-foot cube), and the cube is a maximum, not a fixed size. Not captured: creature designation, mental alarm range of 1 mile, audible alarm heard within 60 feet for 10 seconds.
- **areaOfEffectShape**: passes disagree; marked unsure
  - A: `"NONE"` (unsure) — "an area within range that is no larger than a 20-foot cube"
  - B: `"CUBE"` (unsure) — "an area within range that is no larger than a 20-foot cube"
- **areaOfEffectSize**: passes disagree; marked unsure
  - A: `null`
  - B: `20` (unsure) — "an area within range that is no larger than a 20-foot cube"

## Alter Self (`srd_alter-self`)
- note A: Three options (Aquatic Adaptation, Change Appearance, Natural Weapons). Natural Weapons: unarmed strikes deal 1d6 bludgeoning, piercing, or slashing damage (type chosen by the natural weapon, so damageType null) with a +1 bonus to attack and damage rolls (baseDamage 1). This is weapon-attack damage granted by the spell, not a spell attack, and only applies with that option; row marked unsure. Normal unarmed-strike ability modifier is not stated in the text and not added.
- note B: Damages left empty: the Natural Weapons option makes your unarmed strikes deal 1d6 bludgeoning, piercing, or slashing damage (chosen with the weapon) with a +1 bonus to attack and damage rolls; that is weapon damage from unarmed strikes, not damage dealt by the spell itself. Aquatic Adaptation and Change Appearance options not captured.
- **damages**: passes disagree; marked unsure
  - A: `[{"die":"D6","amount":1,"baseDamage":1,"damageType":null,"valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` (unsure) — "unarmed strikes deal 1d6 bludgeoning, piercing, or slashing damage"
  - B: `[]`

## Animal Friendship (`srd_animal-friendship`)
- note A: Spell fails if the beast's Intelligence is 4 or higher; the beast must see and hear you. Ends if you or a companion harms the target.
- note B: Not captured: the spell fails if the beast's Intelligence is 4 or higher; the beast must see and hear you; charmed condition; the spell ends if you or a companion harms the target.
- **saveAbility**: contradicts Open5e (INT)
  - A: `"WIS"` — "must succeed on a Wisdom saving throw"
  - B: `"WIS"` — "succeed on a Wisdom saving throw"

## Animate Dead (`srd_animate-dead`)
- note A: Creates one skeleton or zombie (stats not in text), controlled for 24 hours; recasting reasserts control over up to four creatures instead of animating a new one. Upcast: two additional creatures per slot level above 3rd; upcast targetCount models the animate case (3 at 4th ... 13 at 9th) and is unsure because creature count may belong in a note; the reassert case would be 4 + 2 per level (not captured).
- note B: targetCount 1 is inferred from the singular "a pile of bones or a corpse"; the text does not state a number explicitly, so it is marked unsure. Upcast targetCount holds the number of corpses animated per casting (3 at 4th, 5 at 5th, up to 13 at 9th); marked unsure because it counts created creatures rather than spell targets. Not captured: the creature is under your control for 24 hours (the spell's duration is instantaneous); recasting reasserts control over up to four creatures instead of animating a new one; bonus-action commands within 60 feet.
- **targetCount**: marked unsure
  - A: `1` — "Choose a pile of bones or a corpse"
  - B: `1` (unsure) — "Choose a pile of bones or a corpse of a Medium or Small humanoid"
- **upcastRows**: marked unsure
  - A: `[{"level":4,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":3,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":5,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":5,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":6,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":7,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":7,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":9,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":8,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":11,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":9,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":13,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null}]` (unsure) — "two additional undead creatures for each slot level above 3rd"
  - B: `[{"level":4,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":3,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":5,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":5,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":6,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":7,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":7,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":9,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":8,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":11,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":9,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":13,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null}]` (unsure) — "you animate or reassert control over two additional undead creatures for each slot level above 3rd"

## Antilife Shell (`srd_antilife-shell`)
- note A: Barrier in a 10-foot radius centered on and moving with you; the text gives a radius but does not name the shape, so SPHERE is unsure. Hedges out creatures other than undead and constructs; spell ends if you force an affected creature through the barrier.
- note B: The barrier is a 10-foot-radius area centered on the caster and moves with you; recorded as a sphere. Not captured: only creatures other than undead and constructs are hedged out; the spell ends if you force an affected creature through the barrier.
- **areaOfEffectShape**: marked unsure
  - A: `"SPHERE"` (unsure) — "extends out from you in a 10-foot radius"
  - B: `"SPHERE"` — "extends out from you in a 10-foot radius"

## Antipathy/Sympathy (`srd_antipathysympathy`)
- note A: Target is a Huge or smaller object or creature, or an area no larger than a 200-foot cube (upper bound, not a created shaped area), so area NONE (unsure) and targetCount 1 (unsure). Affects a specified kind of intelligent creature within 60 feet or able to see the target: antipathy frightens, sympathy compels approach. Repeat Wisdom saves when not within 60 feet/unable to see and every 24 hours; success grants 1-minute immunity.
- note B: Area marked unsure: the 200-foot cube is only one target option (the other is a Huge or smaller object or creature) and is a maximum, not a fixed size. targetCount 1 is inferred from "You target something", not an explicit number; the Wisdom save is made by creatures of the designated kind that approach the target, not by the target itself. Not captured: antipathy (frightened) versus sympathy (compelled to approach) choice, the 60-foot trigger distance, repeated saves every 24 hours, 1-minute immunity after a successful save.
- **areaOfEffectShape**: passes disagree; marked unsure
  - A: `"NONE"` (unsure) — "an area that is no larger than a 200-foot cube"
  - B: `"CUBE"` (unsure) — "an area that is no larger than a 200-foot cube"
- **areaOfEffectSize**: passes disagree; marked unsure
  - A: `null`
  - B: `200` (unsure) — "an area that is no larger than a 200-foot cube"
- **targetCount**: marked unsure
  - A: `1` (unsure) — "You target something within range"
  - B: `1` (unsure) — "You target something within range"

## Arcane Hand (`srd_arcane-hand`)
- note A: Options are alternatives, not summed: Clenched Fist (melee spell attack, 4d8 force) and Grasping Hand crush (2d6 bludgeoning + your spellcasting ability modifier, as a bonus action while grappling; no row for the modifier since it names no fixed ability). Grasping Hand damage increases by 2d6 per slot level above 5th (4d6 at 6th ... 10d6 at 9th); not expressible in upcast rows. Forceful Hand (contested Strength check, push 5 ft + 5x spellcasting modifier) and Interposing Hand (half cover) deal no damage. Hand has AC 20, HP equal to your hit point maximum, Str 26, Dex 10; moves up to 60 feet as a bonus action. targetCount 1 reflects the single-target options (unsure).
- note B: Base damage row is the Clenched Fist option (4d8 force, melee spell attack). Not captured as a row: the Grasping Hand crush deals 2d6 bludgeoning + your spellcasting ability modifier as a bonus action while grappling (an alternative option, and "your spellcasting ability modifier" names no fixed ability); it increases by 2d6 per slot level above 5th. Forceful Hand (contested Strength push of 5 feet plus five times your spellcasting ability modifier) and Interposing Hand (half cover) not captured. targetCount left null: each option affects one creature within 5 feet of the hand, but the spell's target is the space where the hand appears.
- **targetCount**: passes disagree; marked unsure
  - A: `1` (unsure) — "The hand strikes one creature or object"
  - B: `null`
- **damages**: passes disagree
  - A: `[{"die":"D8","amount":4,"baseDamage":null,"damageType":"FORCE","valueSource":"FLAT","abilityRef":null,"castQuantity":1},{"die":"D6","amount":2,"baseDamage":null,"damageType":"BLUDGEONING","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` — "the target takes 4d8 force damage; bludgeoning damage equal to 2d6 + your spellcasting ability modifier"
  - B: `[{"die":"D8","amount":4,"baseDamage":null,"damageType":"FORCE","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` — "On a hit, the target takes 4d8 force damage"
