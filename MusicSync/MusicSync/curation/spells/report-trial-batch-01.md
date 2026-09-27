# Curation report: pass1-opus vs pass2-opus

10 of 315 fields flagged (batch-01).

## Acid Splash (`srd_acid-splash`)
- note A: Targets one creature, or two creatures within 5 feet of each other; targetCount set to the maximum of 2 (unsure).
- note B: targetCount is unsure: the caster chooses one creature, or two creatures within 5 feet of each other; 2 is the maximum.
- **targetCount**: marked unsure
  - A: `2` (unsure) — "choose two creatures within range that are within 5 feet of each other"
  - B: `2` (unsure) — "choose two creatures within range that are within 5 feet of each other"

## Alarm (`srd_alarm`)
- note A: Wards a door, a window, or an area no larger than a 20-foot cube (an upper bound, not a created shaped area), so area left as NONE (unsure; could be read as CUBE 20). Designated creatures don't trigger it; mental alarm works within 1 mile, audible alarm is a hand bell for 10 seconds within 60 feet.
- note B: The warded target is a door, a window, or an area no larger than a 20-foot cube; this is an upper bound on a chosen area rather than a fixed shaped area, so area is NONE (unsure; could be CUBE 20). Mental alarm works within 1 mile; audible alarm is heard within 60 feet. Designated creatures do not trigger it.
- **areaOfEffectShape**: marked unsure
  - A: `"NONE"` (unsure) — "an area within range that is no larger than a 20-foot cube"
  - B: `"NONE"` (unsure)

## Alter Self (`srd_alter-self`)
- note A: Three options (Aquatic Adaptation, Change Appearance, Natural Weapons). Natural Weapons: unarmed strikes deal 1d6 bludgeoning, piercing, or slashing damage (type chosen by the natural weapon, so damageType null) with a +1 bonus to attack and damage rolls (baseDamage 1). This is weapon-attack damage granted by the spell, not a spell attack, and only applies with that option; row marked unsure. Normal unarmed-strike ability modifier is not stated in the text and not added.
- note B: Damage only applies with the Natural Weapons option: unarmed strikes deal 1d6 bludgeoning, piercing, or slashing damage (chosen per natural weapon, so damageType null) with a +1 bonus to attack and damage rolls (baseDamage 1). These are unarmed strikes, not spell attacks, so attackRoll is false. Unsure whether this option damage belongs in damages at all. Other options (Aquatic Adaptation, Change Appearance) not captured.
- **damages**: marked unsure
  - A: `[{"die":"D6","amount":1,"baseDamage":1,"damageType":null,"valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` (unsure) — "unarmed strikes deal 1d6 bludgeoning, piercing, or slashing damage"
  - B: `[{"die":"D6","amount":1,"baseDamage":1,"damageType":null,"valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` (unsure) — "Your unarmed strikes deal 1d6 bludgeoning, piercing, or slashing damage"

## Animal Friendship (`srd_animal-friendship`)
- note A: Spell fails if the beast's Intelligence is 4 or higher; the beast must see and hear you. Ends if you or a companion harms the target.
- note B: The spell fails if the beast's Intelligence is 4 or higher; it ends if you or a companion harms the target.
- **saveAbility**: contradicts Open5e (INT)
  - A: `"WIS"` — "must succeed on a Wisdom saving throw"
  - B: `"WIS"` — "must succeed on a Wisdom saving throw"

## Animate Dead (`srd_animate-dead`)
- note A: Creates one skeleton or zombie (stats not in text), controlled for 24 hours; recasting reasserts control over up to four creatures instead of animating a new one. Upcast: two additional creatures per slot level above 3rd; upcast targetCount models the animate case (3 at 4th ... 13 at 9th) and is unsure because creature count may belong in a note; the reassert case would be 4 + 2 per level (not captured).
- note B: Creates one skeleton or zombie, controlled for 24 hours. Recasting instead reasserts control over up to four creatures animated with this spell (base); upcast adds two creatures per slot level above 3rd to either count, so the reassert count (4, then 6 at 4th ... 16 at 9th) is not captured. Upcast targetCount reflects new animations (1 + 2 per level above 3rd).
- **upcastRows**: marked unsure
  - A: `[{"level":4,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":3,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":5,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":5,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":6,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":7,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":7,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":9,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":8,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":11,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":9,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":13,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null}]` (unsure) — "two additional undead creatures for each slot level above 3rd"
  - B: `[{"level":4,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":3,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":5,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":5,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":6,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":7,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":7,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":9,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":8,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":11,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":9,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":13,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null}]` — "you animate or reassert control over two additional undead creatures for each slot level above 3rd"

## Antilife Shell (`srd_antilife-shell`)
- note A: Barrier in a 10-foot radius centered on and moving with you; the text gives a radius but does not name the shape, so SPHERE is unsure. Hedges out creatures other than undead and constructs; spell ends if you force an affected creature through the barrier.
- note B: Shape is unsure: the text gives a 10-foot-radius barrier centered on and moving with you but never names a sphere. The barrier hedges out creatures other than undead and constructs.
- **areaOfEffectShape**: marked unsure
  - A: `"SPHERE"` (unsure) — "extends out from you in a 10-foot radius"
  - B: `"SPHERE"` (unsure) — "barrier extends out from you in a 10-foot radius"

## Antipathy/Sympathy (`srd_antipathysympathy`)
- note A: Target is a Huge or smaller object or creature, or an area no larger than a 200-foot cube (upper bound, not a created shaped area), so area NONE (unsure) and targetCount 1 (unsure). Affects a specified kind of intelligent creature within 60 feet or able to see the target: antipathy frightens, sympathy compels approach. Repeat Wisdom saves when not within 60 feet/unable to see and every 24 hours; success grants 1-minute immunity.
- note B: The target is a Huge or smaller object or creature, or an area no larger than a 200-foot cube (an upper bound, so area is NONE); targetCount 1 is unsure because the target may be an area. The aura affects a chosen kind of intelligent creature within 60 feet or able to see the target. Repeated Wisdom saves (on ending a turn away from the target, every 24 hours) not captured.
- **areaOfEffectShape**: marked unsure
  - A: `"NONE"` (unsure) — "an area that is no larger than a 200-foot cube"
  - B: `"NONE"`
- **targetCount**: marked unsure
  - A: `1` (unsure) — "You target something within range"
  - B: `1` (unsure) — "You target something within range"

## Arcane Hand (`srd_arcane-hand`)
- note A: Options are alternatives, not summed: Clenched Fist (melee spell attack, 4d8 force) and Grasping Hand crush (2d6 bludgeoning + your spellcasting ability modifier, as a bonus action while grappling; no row for the modifier since it names no fixed ability). Grasping Hand damage increases by 2d6 per slot level above 5th (4d6 at 6th ... 10d6 at 9th); not expressible in upcast rows. Forceful Hand (contested Strength check, push 5 ft + 5x spellcasting modifier) and Interposing Hand (half cover) deal no damage. Hand has AC 20, HP equal to your hit point maximum, Str 26, Dex 10; moves up to 60 feet as a bonus action. targetCount 1 reflects the single-target options (unsure).
- note B: The two damage rows are alternative options, not cumulative: row 1 is Clenched Fist (4d8 force on a melee spell attack hit), row 2 is Grasping Hand crush (2d6 bludgeoning + your spellcasting ability modifier, used as a bonus action while grappling; the modifier names no fixed ability so no bonus row). Grasping Hand damage also increases by 2d6 per slot level above 5th (4d6 at 6th ... 10d6 at 9th); upcast columns only scale the base row, so this is noted here. Forceful Hand and Grasping Hand use contested Strength checks, not saves. The hand has AC 20 and hit points equal to your hit point maximum.
- **targetCount**: passes disagree; marked unsure
  - A: `1` (unsure) — "The hand strikes one creature or object"
  - B: `null`
- **damages**: marked unsure; contradicts Open5e (damage_types ["force"])
  - A: `[{"die":"D8","amount":4,"baseDamage":null,"damageType":"FORCE","valueSource":"FLAT","abilityRef":null,"castQuantity":1},{"die":"D6","amount":2,"baseDamage":null,"damageType":"BLUDGEONING","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` — "the target takes 4d8 force damage; bludgeoning damage equal to 2d6 + your spellcasting ability modifier"
  - B: `[{"die":"D8","amount":4,"baseDamage":null,"damageType":"FORCE","valueSource":"FLAT","abilityRef":null,"castQuantity":1},{"die":"D6","amount":2,"baseDamage":null,"damageType":"BLUDGEONING","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` (unsure) — "the target takes 4d8 force damage; bludgeoning damage equal to 2d6 + your spellcasting ability modifier"

# Silent under pass1-opus+pass2-opus, but pass2-fable differs

2 field(s).

- **Alarm / areaOfEffectSize**
  - A=B: `null`
  - C: `20` — "an area within range that is no larger than a 20-foot cube"
  - C note: Area marked unsure: the warded area is only one of three target options (a door, a window, or an area no larger than a 20-foot cube), and the cube is a maximum, not a fixed size. Not captured: creature designation, mental alarm range of 1 mile, audible alarm heard within 60 feet for 10 seconds.

- **Antipathy/Sympathy / areaOfEffectSize**
  - A=B: `null`
  - C: `200` — "an area that is no larger than a 200-foot cube"
  - C note: Area marked unsure: the 200-foot cube is only one target option (the other is a Huge or smaller object or creature) and is a maximum, not a fixed size. targetCount 1 is inferred from "You target something", not an explicit number; the Wisdom save is made by creatures of the designated kind that approach the target, not by the target itself. Not captured: antipathy (frightened) versus sympathy (compelled to approach) choice, the 60-foot trigger distance, repeated saves every 24 hours, 1-minute immunity after a successful save.
