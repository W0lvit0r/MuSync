# Curation report: pass1-opus vs pass2-opus

115 of 6699 fields flagged (batch-01, batch-02, batch-03, batch-04, batch-05, batch-06, batch-07, batch-08, batch-09, batch-10, batch-11, batch-12, batch-13, batch-14, batch-15, batch-16, batch-17, batch-18, batch-19, batch-20, batch-21, batch-22).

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

## Astral Projection (`srd_astral-projection`)
- note A: Duration is 'special': the spell lasts until you use your action to dismiss it, or ends early for a creature via dispel magic or dropping to 0 hit points; UNTIL_DISPELLED is a best-fit guess (unsure). targetCount 9 = you plus up to eight willing creatures (unsure whether the caster should count). Astral travel effects not captured.
- note B: Duration is 'special': the spell lasts until you use your action to dismiss it or it ends early (dispel magic, dropping to 0 hit points); UNTIL_DISPELLED is a best guess. targetCount 9 counts the caster plus up to eight willing creatures; unsure whether the caster should be counted. Material cost is per affected creature.
- **duration**: marked unsure
  - A: `0` (unsure) — "special"
  - B: `0` (unsure) — "special"
- **durationUnit**: marked unsure
  - A: `"UNTIL_DISPELLED"` (unsure) — "special"
  - B: `"UNTIL_DISPELLED"` (unsure) — "special"
- **targetCount**: marked unsure
  - A: `9` (unsure) — "You and up to eight willing creatures"
  - B: `9` (unsure) — "You and up to eight willing creatures"

## Beacon of Hope (`srd_beacon-of-hope`)
- note A: Targets any number of creatures within range (no fixed targetCount). Advantage on Wisdom and death saving throws and maximum healing are not captured.
- note B: Targets 'any number of creatures within range' (no fixed count). Advantage on Wisdom and death saving throws and maximized healing are not captured; the spell itself heals nothing.
- **saveAbility**: contradicts Open5e (WIS)
  - A: `null`
  - B: `null`

## Bestow Curse (`srd_bestow-curse`)
- note A: Curse options not captured. One option makes your attacks and spells deal an extra 1d8 necrotic damage to the target; this is conditional on the chosen curse and on your other attacks, so it is not a damage row. Upcast: 4th level concentration up to 10 minutes; 5th level or higher 8 hours without concentration; 7th 24 hours; 9th until dispelled (the level-9 row sets durationUnit UNTIL_DISPELLED with duration null because a 0 duration is rejected; the carried-forward 24 has no meaning under UNTIL_DISPELLED).
- note B: Curse options are not captured, including the optional extra 1d8 necrotic damage from your attacks and spells against the cursed target (conditional on the chosen curse, so no damage row). The per-turn Wisdom save of the action-wasting option is also not captured. At 9th level the spell lasts until dispelled; the validator rejects duration 0 in an upcast row, so that row sets only durationUnit UNTIL_DISPELLED with duration null (unsure how the model should express it).
- **upcastRows**: marked unsure
  - A: `[{"level":4,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":10,"durationUnit":"MINUTE","areaSize":null,"concentration":null},{"level":5,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":8,"durationUnit":"HOUR","areaSize":null,"concentration":false},{"level":7,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":24,"durationUnit":"HOUR","areaSize":null,"concentration":null},{"level":9,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":"UNTIL_DISPELLED","areaSize":null,"concentration":null}]` — "4th level or higher, the duration is concentration, up to 10 minutes"
  - B: `[{"level":4,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":10,"durationUnit":"MINUTE","areaSize":null,"concentration":null},{"level":5,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":8,"durationUnit":"HOUR","areaSize":null,"concentration":false},{"level":7,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":24,"durationUnit":"HOUR","areaSize":null,"concentration":null},{"level":9,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":"UNTIL_DISPELLED","areaSize":null,"concentration":null}]` (unsure) — "the duration is concentration, up to 10 minutes"

## Branding Smite (`srd_branding-smite`)
- note A: Damage is delivered by the caster's next weapon attack hit, not a spell attack, so attackRoll is false. The 5-foot radius of dim light shed by the target and the invisibility effects are not an area of effect and are not captured.
- note B: Extra damage rides on your next weapon attack hit (a weapon attack, not a spell attack, so attackRoll is false). Target becomes visible, sheds dim light in a 5-foot radius, and cannot become invisible until the spell ends.
- **targetCount**: passes disagree
  - A: `1` — "hit a creature with a weapon attack"
  - B: `null`

## Call Lightning (`srd_call-lightning`)
- note A: Area unsure: the 60-foot-radius, 10-foot-tall cylinder is the storm cloud centred 100 feet above the caster; each bolt actually damages creatures within 5 feet of a chosen point, which is not captured. Caster can use an action on each turn to call another bolt for the duration (repeat not captured in castQuantity). Outdoors in stormy conditions the damage increases by 1d10 (not captured). Half damage on a successful save.
- note B: Area recorded as the 5-foot radius around the bolt point (unsure); the spell also creates a storm cloud cylinder 60-foot radius, 10 feet tall, 100 feet above you, not captured. You can use your action on each turn to call another bolt. Outdoors in stormy conditions the damage increases by 1d10 (not modelled). Half damage on a successful save.
- **areaOfEffectShape**: passes disagree; marked unsure
  - A: `"CYLINDER"` (unsure) — "cylinder that is 10 feet tall with a 60-foot radius"
  - B: `"SPHERE"` (unsure) — "within 5 feet of that point"
- **areaOfEffectSize**: passes disagree; marked unsure
  - A: `60` (unsure) — "cylinder that is 10 feet tall with a 60-foot radius"
  - B: `5` (unsure) — "within 5 feet of that point"
- **areaOfEffectSize2**: passes disagree; marked unsure
  - A: `10` (unsure) — "cylinder that is 10 feet tall with a 60-foot radius"
  - B: `null`

## Chain Lightning (`srd_chain-lightning`)
- note A: targetCount 4 = the first target plus as many as three other targets within 30 feet of it (an upper bound); each target is hit by only one bolt, so castQuantity stays 1 per target. Upcast adds one target per slot level above 6th. Targets can be creatures or objects. Half damage on a successful save.
- note B: targetCount = first target plus up to three others within 30 feet of it; targets can be creatures or objects, each hit by only one bolt. Half damage on a successful save.
- **targetCount**: marked unsure
  - A: `4` (unsure) — "as many as three other targets"
  - B: `4` — "as many as three other targets"

## Contact Other Plane (`srd_contact-other-plane`)
- note A: The saving throw (fixed DC 15 Intelligence) and the 6d6 psychic damage apply to the caster, not a target; on failure the caster is also insane until a long rest. Captured as saveAbility INT and a damage row but marked unsure since they are a self-inflicted risk. On success, up to five one-word-answer questions.
- note B: Unsure: the caster (not a target) makes a fixed DC 15 Intelligence save, and on a failure the caster takes 6d6 psychic damage and is insane until a long rest. On a success, ask up to five questions answered with one word.
- **saveAbility**: marked unsure
  - A: `"INT"` (unsure) — "make a DC 15 intelligence saving throw"
  - B: `"INT"` (unsure) — "make a DC 15 intelligence saving throw"
- **damages**: marked unsure
  - A: `[{"die":"D6","amount":6,"baseDamage":null,"damageType":"PSYCHIC","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` (unsure) — "you take 6d6 psychic damage"
  - B: `[{"die":"D6","amount":6,"baseDamage":null,"damageType":"PSYCHIC","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` (unsure) — "you take 6d6 psychic damage"

## Control Water (`srd_control-water`)
- note A: Four selectable effects (Flood, Part Water, Redirect Flow, Whirlpool); only the Whirlpool deals damage and calls for a save. The 2d8 bludgeoning (half on a successful Strength save) applies when a creature enters the vortex for the first time on a turn or starts its turn there; objects take 2d8 bludgeoning each round in the vortex. Cube size is a maximum ('up to'). Flood height, wave, vortex dimensions and the Athletics check are not modeled.
- note B: Cube is a maximum ("up to 100 feet"). Four selectable effects (Flood, Part Water, Redirect Flow, Whirlpool), switchable as an action, are not modelled. The 2d8 bludgeoning damage and STR save apply only to the Whirlpool effect, each time a creature enters or starts its turn in the vortex (half on success; objects take 2d8 each round); damage row marked unsure because it is conditional and repeating. Pull, Athletics escape check, wave/capsize chance not modelled.
- **damages**: marked unsure
  - A: `[{"die":"D8","amount":2,"baseDamage":null,"damageType":"BLUDGEONING","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` (unsure) — "takes 2d8 bludgeoning damage"
  - B: `[{"die":"D8","amount":2,"baseDamage":null,"damageType":"BLUDGEONING","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` (unsure) — "takes 2d8 bludgeoning damage"

## Create or Destroy Water (`srd_create-or-destroy-water`)
- note A: The 30-foot cube applies only to the alternative modes (water falls as rain / destroy fog); the main modes create or destroy up to 10 gallons of water in an open container. At higher levels you get either +10 gallons or +5 feet of cube per slot level above 1st; only the cube growth is captured in upcast areaSize, the gallons alternative is not modeled.
- note B: Create or destroy up to 10 gallons of water in an open container, OR rain / destroy fog in a 30-foot cube; the cube is only the alternative mode, hence unsure. Upcast is either +10 gallons OR +5 feet cube per slot level above 1st; only the cube growth is captured in areaSize, gallons not modelled.
- **areaOfEffectShape**: marked unsure
  - A: `"CUBE"` (unsure) — "in a 30-foot cube within range"
  - B: `"CUBE"` (unsure) — "in a 30-foot cube"
- **areaOfEffectSize**: marked unsure
  - A: `30` (unsure) — "in a 30-foot cube within range"
  - B: `30` (unsure) — "30-foot cube"
- **upcastRows**: marked unsure
  - A: `[{"level":2,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":null,"areaSize":35,"concentration":null},{"level":3,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":null,"areaSize":40,"concentration":null},{"level":4,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":null,"areaSize":45,"concentration":null},{"level":5,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":null,"areaSize":50,"concentration":null},{"level":6,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":null,"areaSize":55,"concentration":null},{"level":7,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":null,"areaSize":60,"concentration":null},{"level":8,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":null,"areaSize":65,"concentration":null},{"level":9,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":null,"areaSize":70,"concentration":null}]` (unsure) — "the size of the cube increases by 5 feet, for each slot level above 1st"
  - B: `[{"level":2,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":null,"areaSize":35,"concentration":null},{"level":3,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":null,"areaSize":40,"concentration":null},{"level":4,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":null,"areaSize":45,"concentration":null},{"level":5,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":null,"areaSize":50,"concentration":null},{"level":6,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":null,"areaSize":55,"concentration":null},{"level":7,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":null,"areaSize":60,"concentration":null},{"level":8,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":null,"areaSize":65,"concentration":null},{"level":9,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":null,"areaSize":70,"concentration":null}]` (unsure) — "the size of the cube increases by 5 feet, for each slot level above 1st"

## Create Undead (`srd_create-undead`)
- note A: Only castable at night; each corpse becomes a ghoul under your control for 24 hours (recast to reassert control over up to three). Upcast targetCount tracks ghouls only; the alternatives (8th: two ghasts or wights; 9th: three ghasts or wights, or two mummies) are not modeled. Material cost is per corpse.
- note B: Only castable at night; corpses become ghouls under your control for 24 hours (recast to reassert). Upcast targetCount counts ghouls; alternatives not modelled: 8th level two ghasts or wights, 9th level three ghasts or wights or two mummies.
- **upcastRows**: marked unsure
  - A: `[{"level":7,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":4,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":8,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":5,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":9,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":6,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null}]` (unsure) — "four ghouls ... five ghouls ... six ghouls"
  - B: `[{"level":7,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":4,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":8,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":5,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":9,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":6,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null}]` — "four ghouls ... five ghouls ... six ghouls"

## Creation (`srd_creation`)
- note A: Duration is Special: it depends on the object's material (vegetable matter 1 day, stone or crystal 12 hours, precious metals 1 hour, gems 10 minutes, adamantine or mithral 1 minute; shortest applies for mixed materials). 1 DAY is the vegetable-matter maximum, marked unsure. The created object must fit within a 5-foot cube; this is an object size, not an area of effect, so area is NONE. At higher levels the cube grows by 5 feet per slot level above 5th, not modeled since there is no area.
- note B: Duration is special; 1 day (vegetable matter, the longest case) given as best value, unsure. It depends on material (vegetable matter 1 day, stone or crystal 12 hours, precious metals 1 hour, gems 10 minutes, adamantine or mithral 1 minute; shortest applies). The created object must be no larger than a 5-foot cube; this is an object size limit, not an area of effect, so area left NONE. Upcast increases the cube by 5 feet per slot level above 5th; not captured.
- **duration**: marked unsure
  - A: `1` (unsure) — "special"
  - B: `1` (unsure) — "Vegetable matter** 1 day"
- **durationUnit**: marked unsure
  - A: `"DAY"` (unsure) — "special"
  - B: `"DAY"` (unsure) — "Vegetable matter** 1 day"

## Detect Thoughts (`srd_detect-thoughts`)
- note A: Focuses on one creature at a time within 30 feet (can shift to another creature as an action); targetCount 1 marked unsure since it is one at a time rather than a fixed set of targets. WIS save only when probing deeper; target can end the spell with a contested Intelligence check. Can also search for thinking creatures within 30 feet; blocked by 2 feet of rock, 2 inches of metal other than lead, or a thin sheet of lead. Creatures with Intelligence 3 or lower or no language are unaffected.
- note B: Not captured: creatures must be within 30 feet of you; the Wisdom save applies only when probing deeper; the target can end the spell with a contested Intelligence check; presence-detection within 30 feet.
- **saveAbility**: contradicts Open5e (INT)
  - A: `"WIS"` — "the target must make a Wisdom saving throw"
  - B: `"WIS"` — "the target must make a Wisdom saving throw"
- **targetCount**: marked unsure
  - A: `1` (unsure) — "focus your mind on any one creature"
  - B: `1` — "focus your mind on any one creature"

## Dimension Door (`srd_dimension-door`)
- note A: The 4d6 force damage is only a mishap (you and any creature traveling with you take it if you would arrive in an occupied space, and the teleport fails); deliberately not recorded as spell damage, hence damages marked unsure. Can bring one willing creature of your size or smaller within 5 feet, plus carried objects.
- note B: Not captured: you and any creature traveling with you take 4d6 force damage only if you would arrive in an occupied space (a mishap, not the spell's effect), so no damage row was added. You can bring one willing creature within 5 feet; this is a passenger, not a target count.
- **damages**: marked unsure
  - A: `[]` (unsure)
  - B: `[]` (unsure)

## Dream (`srd_dream`)
- note A: Range is "Special": the target only has to be on the same plane of existence as you, so UNLIMITED is a best fit (unsure); the messenger is you or a willing creature you touch. The 3d6 psychic damage and the WIS save apply only if you make the messenger monstrous; damage is taken when the target wakes, only on a failed save. Disadvantage on the save if you have a body part of the target. Not modelled.
- note B: Range is "Special": the target must be a creature known to you on the same plane of existence; UNLIMITED is a best guess (unsure). The messenger is you or a willing creature you touch. The 3d6 psychic damage and the no-rest nightmare only occur if the messenger is made terrifying and the target fails its WIS save, and the damage is dealt when the target wakes up. Disadvantage on the save if you have a body part of the target.
- **rangeType**: marked unsure
  - A: `"UNLIMITED"` (unsure) — "Special"
  - B: `"UNLIMITED"` (unsure) — "Special"

## Earthquake (`srd_earthquake`)
- note A: Area is a 100-foot-radius circle on the ground (not a model shape), so area is NONE. Several saves: CON save for concentrating creatures, DEX save each turn or knocked prone, DEX save vs fissures (1d6 fissures, 1d10 x 10 feet deep), DEX save vs structure collapse; DEX recorded (unsure). The 5d6 bludgeoning row is conditional on a structure collapsing near the creature (half on success); the tremor also deals a flat 50 bludgeoning damage to structures when cast and at the start of each of your turns, which is not modelled.
- note B: Area is a 100-foot-radius circle on the ground (not a supported shape), so area is NONE. Multiple saves: concentrating creatures make a CON save or lose concentration; creatures on the ground make a DEX save or fall prone; fissures (1d6 fissures, 1d10 x 10 feet deep, 10 feet wide) require a DEX save or fall in; DEX is recorded as the main save (unsure). The 5d6 bludgeoning (half on a successful DEX save) is conditional: only for creatures near a collapsing structure; recorded as a row but marked unsure. Structures take 50 bludgeoning damage when cast and at the start of each of your turns; not captured as a row. Buried creatures need a DC 20 Strength (Athletics) check to escape.
- **saveAbility**: marked unsure; contradicts Open5e (CON)
  - A: `"DEX"` (unsure) — "must make a dexterity saving throw"
  - B: `"DEX"` (unsure) — "must make a dexterity saving throw"
- **damages**: marked unsure
  - A: `[{"die":"D6","amount":5,"baseDamage":null,"damageType":"BLUDGEONING","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` (unsure) — "the creature takes 5d6 bludgeoning damage"
  - B: `[{"die":"D6","amount":5,"baseDamage":null,"damageType":"BLUDGEONING","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` (unsure) — "the creature takes 5d6 bludgeoning damage"

## Faithful Hound (`srd_faithful-hound`)
- note A: The damage comes from the hound's bite, made at the start of each of your turns against one hostile creature within 5 feet of the hound; the bite uses spellcasting ability modifier + proficiency bonus as its attack bonus (attackRoll marked unsure because the text doesn't call it a 'spell attack'). Hound is invisible, can't be harmed, barks at intruders within 30 feet, sees invisible/Ethereal; spell ends if you move more than 100 feet away or dismiss it.
- note B: The damage comes from the conjured hound's bite, made at the start of each of your turns against one hostile creature within 5 feet of the hound; its attack bonus is spellcasting ability modifier + proficiency bonus (effectively a spell attack, but the text doesn't call it one, hence attackRoll unsure). Also not captured: the hound is invisible to everyone but you and can't be harmed, barks at Small or larger creatures within 30 feet that don't speak the password, sees invisible creatures and into the Ethereal Plane, ignores illusions; the spell ends early if you dismiss it or move more than 100 feet away.
- **attackRoll**: marked unsure; contradicts Open5e (false)
  - A: `true` (unsure) — "The hound's attack bonus is equal to your spellcasting ability modifier + your proficiency bonus"
  - B: `true` (unsure) — "The hound's attack bonus is equal to your spellcasting ability modifier + your proficiency bonus"
- **targetCount**: passes disagree
  - A: `1` — "bite one creature within 5 feet"
  - B: `null`

## Flame Strike (`srd_flame-strike`)
- note A: Half damage on a successful save. Upcast: at slot 6th+ the fire damage OR the radiant damage (caster's choice) increases by 1d6 per slot level above 5th; because the caster picks which row scales, this is not expressible as a base-row dieAmount and upcastRows is left empty (would be +1d6 to one of the two 4d6 rows per level: 5d6 at 6th ... 8d6 at 9th).
- note B: Upcast: the extra 1d6 per slot level above 5th goes to the fire OR the radiant damage, at the caster's choice. Rows scale the base (fire) row; the radiant choice cannot be expressed, hence unsure. Half damage on a successful save.
- **damages**: contradicts Open5e (damage_types ["fire"])
  - A: `[{"die":"D6","amount":4,"baseDamage":null,"damageType":"FIRE","valueSource":"FLAT","abilityRef":null,"castQuantity":1},{"die":"D6","amount":4,"baseDamage":null,"damageType":"RADIANT","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` — "4d6 fire damage and 4d6 radiant damage"
  - B: `[{"die":"D6","amount":4,"baseDamage":null,"damageType":"FIRE","valueSource":"FLAT","abilityRef":null,"castQuantity":1},{"die":"D6","amount":4,"baseDamage":null,"damageType":"RADIANT","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` — "4d6 fire damage and 4d6 radiant damage"
- **upcastRows**: passes disagree; marked unsure
  - A: `[]` (unsure)
  - B: `[{"level":6,"dieAmount":5,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":7,"dieAmount":6,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":8,"dieAmount":7,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null},{"level":9,"dieAmount":8,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":null,"areaSize":null,"concentration":null}]` (unsure) — "the fire damage or the radiant damage (your choice) increases by 1d6"

## Forcecage (`srd_forcecage`)
- note A: Area size is unsure: the prison is either a cage up to 20 feet on a side (1/2-inch bars spaced 1/2 inch apart) or a solid box up to 10 feet on a side, at the caster's choice; 20 recorded as the cage maximum. The CHA save applies only to a trapped creature trying to leave via teleportation or interplanar travel. Creatures partially inside are pushed out. The box blocks matter and spells; the cage extends into the Ethereal Plane. Can't be dispelled by dispel magic.
- note B: Area not captured: a cube-shaped prison, either a cage up to 20 feet on a side or a solid box up to 10 feet on a side (caster's choice), so the cube size is not fixed; shape left NONE and marked unsure. The CHA save applies only when a trapped creature tries to leave via teleportation or interplanar travel. Cannot be dispelled by dispel magic; extends into the Ethereal Plane.
- **areaOfEffectShape**: passes disagree; marked unsure
  - A: `"CUBE"` (unsure) — "cube-shaped prison"
  - B: `"NONE"` (unsure)
- **areaOfEffectSize**: passes disagree; marked unsure
  - A: `20` (unsure) — "cube-shaped prison"
  - B: `null`
- **areaOfEffectSize2**: marked unsure
  - A: `null` (unsure)
  - B: `null`

## Gaseous Form (`srd_gaseous-form`)
- note A: Target becomes a misty cloud: only movement is a flying speed of 10 feet, resistance to nonmagical damage, advantage on STR, DEX and CON saves, can pass through cracks and occupy other creatures' spaces, can't fall, talk, manipulate objects, attack or cast spells. Ends if the creature drops to 0 hit points; incorporeal creatures are unaffected.
- note B: Not captured: target becomes a misty cloud with only a 10-foot flying speed, resistance to nonmagical damage, advantage on Strength, Dexterity, and Constitution saves; can pass through cracks; can't talk, manipulate objects, attack, or cast spells. Ends if the creature drops to 0 hit points.
- **saveAbility**: contradicts Open5e (CON)
  - A: `null`
  - B: `null`

## Geas (`srd_geas`)
- note A: Failed save: charmed for the duration. The 5d10 psychic damage is conditional: taken each time the charmed creature acts directly counter to the instructions, no more than once each day. Creatures that can't understand the caster are unaffected; a suicidal command ends the spell; caster can dismiss it as an action; remove curse, greater restoration or wish ends it. Upcast is unsure: at 7th or 8th level the duration is 1 year (no YEAR unit; recorded as 365 DAY), and at 9th level it lasts until ended by remove curse, greater restoration or wish (recorded as durationUnit UNTIL_DISPELLED with duration null, since the validator rejects 0 in an upcast column; the intended amount is 0).
- note B: Target is charmed on a failed save. The 5d10 psychic damage is conditional: dealt only while charmed, each time the target acts directly counter to the instructions, at most once per day; kept as a row but marked unsure. Upcast: 7th/8th-level slot gives a duration of 1 year, recorded as 365 DAY because the model has no year unit (unsure); 9th-level slot lasts until ended by remove curse, greater restoration, or wish, recorded as durationUnit UNTIL_DISPELLED with duration left null (unsure). Spell ends if a suicidal command is issued; caster can end it with an action.
- **damages**: marked unsure
  - A: `[{"die":"D10","amount":5,"baseDamage":null,"damageType":"PSYCHIC","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` — "5d10 psychic damage"
  - B: `[{"die":"D10","amount":5,"baseDamage":null,"damageType":"PSYCHIC","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` (unsure) — "it takes 5d10 psychic damage each time it acts in a manner directly counter"
- **upcastRows**: marked unsure
  - A: `[{"level":7,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":365,"durationUnit":"DAY","areaSize":null,"concentration":null},{"level":9,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":"UNTIL_DISPELLED","areaSize":null,"concentration":null}]` (unsure) — "7th or 8th level, the duration is 1 year"
  - B: `[{"level":7,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":365,"durationUnit":"DAY","areaSize":null,"concentration":null},{"level":9,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":null,"durationUnit":"UNTIL_DISPELLED","areaSize":null,"concentration":null}]` (unsure) — "using a spell slot of 7th or 8th level, the duration is 1 year"

## Globe of Invulnerability (`srd_globe-of-invulnerability`)
- note A: Barrier is described as a 10-foot radius around the caster; shape not explicitly named as a sphere, so SPHERE is marked unsure. Upcast: barrier blocks spells of one level higher for each slot level above 6th (blocked spell level 5 at base); not expressible in upcast columns.
- note B: Upcast: the barrier blocks spells of one level higher for each slot level above 6th (base: 5th level or lower); the model has no column for this, so upcastRows is empty. Sphere shape inferred from "globe"/"radius around you".
- **areaOfEffectShape**: marked unsure
  - A: `"SPHERE"` (unsure) — "a 10-foot radius around you"
  - B: `"SPHERE"` — "10-foot radius around you"
- **areaOfEffectSize**: marked unsure
  - A: `10` (unsure) — "a 10-foot radius around you"
  - B: `10` — "10-foot radius around you"
- **areaOfEffectSize2**: marked unsure
  - A: `null` (unsure)
  - B: `null`

## Glyph of Warding (`srd_glyph-of-warding`)
- note A: Two modes: explosive runes or spell glyph. Area, save and damage describe the explosive runes option only. Damage type is chosen by the caster when creating the glyph (acid, cold, fire, lightning, or thunder), so damageType is null; half damage on a successful save. Duration is 'until dispelled or triggered'; the spell also ends when triggered. Glyph on a surface covers an area no larger than 10 feet in diameter. Spell glyph option stores a spell of 3rd level or lower (up to the slot level when upcast); not captured.
- note B: Damage type chosen by caster (acid, cold, fire, lightning, or thunder), so damageType is null. Area, save and damage apply only to the explosive runes option; the spell glyph option (stores a spell of 3rd level or lower, up to the slot level when upcast) is not modelled. Glyph on a surface covers up to 10 feet in diameter. Duration also ends when triggered. Finding the glyph requires an Intelligence (Investigation) check.
- **areaOfEffectShape**: marked unsure
  - A: `"SPHERE"` — "a 20-foot-radius sphere centered on the glyph"
  - B: `"SPHERE"` (unsure) — "20-foot-radius sphere centered on the glyph"
- **areaOfEffectSize**: marked unsure
  - A: `20` — "a 20-foot-radius sphere centered on the glyph"
  - B: `20` (unsure) — "20-foot-radius sphere"
- **saveAbility**: contradicts Open5e (INT)
  - A: `"DEX"` — "must make a Dexterity saving throw"
  - B: `"DEX"` — "must make a Dexterity saving throw"

## Haste (`srd_haste`)
- note B: Buff effects (doubled speed, +2 AC, advantage on Dexterity saves, extra limited action) and the lethargy when the spell ends are not modelled.
- **saveAbility**: contradicts Open5e (DEX)
  - A: `null`
  - B: `null`

## Heal (`srd_heal`)
- note A: Heals a flat 70 hit points with no dice, which a damage row (die required, amount >= 1) cannot express, so damages is left empty (unsure). Upcast: healing increases by 10 per slot level above 6th (80 at 7th, 90 at 8th, 100 at 9th), not captured since there is no base row. Also ends blindness, deafness and diseases; no effect on constructs or undead.
- note B: Regains a flat 70 hit points with no dice; the damage row requires a die and amount >= 1, so no healing row was added. At higher levels healing increases by 10 per slot level above 6th (80/90/100 at 7th/8th/9th), not captured without a base row. Also ends blindness, deafness and diseases; no effect on constructs or undead.
- **damages**: marked unsure
  - A: `[]` (unsure)
  - B: `[]`

## Heat Metal (`srd_heat-metal`)
- note A: Target is one metal object, not a creature (targetCount 1 marked unsure); damage hits any creature in contact with it. Damage can be repeated with a bonus action on each subsequent turn (not captured). The Constitution save only determines whether the object is dropped; it doesn't reduce damage. Disadvantage on attacks/checks if not dropped is not captured.
- note B: The target is one metal object; damage goes to any creature in physical contact with it (targetCount unsure). The damage can be repeated with a bonus action on each subsequent turn while the spell lasts. The Constitution save is to avoid dropping the object, not to reduce damage; failing to drop it imposes disadvantage on attack rolls and ability checks.
- **targetCount**: marked unsure
  - A: `1` (unsure) — "Choose a manufactured metal object"
  - B: `1` (unsure) — "Choose a manufactured metal object"

## Heroes' Feast (`srd_heroes-feast`)
- note A: Each partaker's hit point maximum increases by 2d10 and it gains the same number of hit points for 24 hours; this HP-maximum increase isn't expressible as a healing row, so damages left empty (unsure). Other benefits (disease/poison cure, poison and frightened immunity, advantage on Wisdom saves) not captured. Material component (1,000gp bowl) is consumed.
- note B: Each partaking creature's hit point maximum increases by 2d10 and it gains the same number of hit points; this is a max-HP increase rather than healing, so no row was added. Also cures diseases and poison, grants immunity to poison and being frightened, and advantage on Wisdom saves for 24 hours. The feast takes 1 hour to consume before benefits apply. Material component (1,000 gp bowl) is consumed.
- **saveAbility**: contradicts Open5e (WIS)
  - A: `null`
  - B: `null`
- **damages**: marked unsure
  - A: `[]` (unsure)
  - B: `[]`

## Holy Aura (`srd_holy-aura`)
- note A: Area is a 30-foot radius around the caster, recorded as SPHERE 30 (unsure: text says radius, not sphere). The Constitution save is made by a fiend or undead attacker that hits an affected creature, not by the aura's targets. Advantage on saves and disadvantage on attacks against affected creatures not captured.
- note B: Area is a 30-foot radius around the caster; shape not named, modelled as a sphere (unsure). Chosen creatures shed dim light, have advantage on all saves, and attackers have disadvantage against them. The Constitution save is made by a fiend or undead that hits an affected creature with a melee attack, or it is blinded.
- **areaOfEffectShape**: marked unsure
  - A: `"SPHERE"` (unsure) — "30-foot radius around you"
  - B: `"SPHERE"` (unsure) — "in a 30-foot radius around you"
- **areaOfEffectSize**: marked unsure
  - A: `30` (unsure) — "30-foot radius around you"
  - B: `30` — "30-foot radius around you"
- **areaOfEffectSize2**: marked unsure
  - A: `null` (unsure)
  - B: `null`

## Hunter's Mark (`srd_hunters-mark`)
- note A: Extra 1d6 damage on each weapon hit has no stated damage type (damageType null). Mark can be moved to a new creature with a bonus action. Advantage on Perception/Survival checks to find it not captured.
- note B: The extra 1d6 is dealt on each weapon hit against the marked target; the damage type is not stated (presumably the weapon's), so damageType is null. Advantage on Perception/Survival checks to find the target; can move the mark with a bonus action if the target drops to 0 hit points.
- **damages**: marked unsure
  - A: `[{"die":"D6","amount":1,"baseDamage":null,"damageType":null,"valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` — "extra 1d6 damage to the target"
  - B: `[{"die":"D6","amount":1,"baseDamage":null,"damageType":null,"valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` (unsure) — "an extra 1d6 damage to the target whenever you hit it with a weapon attack"

## Ice Storm (`srd_ice-storm`)
- note A: Upcast dieAmount scales the bludgeoning (base, first) row only; the cold 4d6 is unchanged. Difficult terrain until end of your next turn not captured.
- note B: Half damage on a successful save. The area becomes difficult terrain until the end of your next turn.
- **damages**: contradicts Open5e (damage_types ["bludgeoning"])
  - A: `[{"die":"D8","amount":2,"baseDamage":null,"damageType":"BLUDGEONING","valueSource":"FLAT","abilityRef":null,"castQuantity":1},{"die":"D6","amount":4,"baseDamage":null,"damageType":"COLD","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` — "2d8 bludgeoning damage and 4d6 cold damage"
  - B: `[{"die":"D8","amount":2,"baseDamage":null,"damageType":"BLUDGEONING","valueSource":"FLAT","abilityRef":null,"castQuantity":1},{"die":"D6","amount":4,"baseDamage":null,"damageType":"COLD","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` — "2d8 bludgeoning damage and 4d6 cold damage"

## Inflict Wounds (`srd_inflict-wounds`)
- **attackRoll**: contradicts Open5e (false)
  - A: `true` — "Make a melee spell attack"
  - B: `true` — "Make a melee spell attack"

## Irresistible Dance (`srd_irresistible-dance`)
- note A: The text gives no initial saving throw; the WIS save is made by the dancing creature as an action to end the spell. Creatures that can't be charmed are immune. Dancing target has disadvantage on DEX saves and attack rolls; others have advantage against it.
- note B: This text gives no initial save; the WIS save is made by the dancing creature as an action to end the spell. Creatures that can't be charmed are immune. Dancing creature has disadvantage on DEX saves and attack rolls; others have advantage against it.
- **saveAbility**: marked unsure; contradicts Open5e (DEX)
  - A: `"WIS"` — "makes a wisdom saving throw to regain control"
  - B: `"WIS"` (unsure) — "makes a wisdom saving throw to regain control"

## Magic Circle (`srd_magic-circle`)
- note A: Affects chosen creature types (celestials, elementals, fey, fiends, undead): cannot willingly enter by nonmagical means, CHA save only to enter via teleportation or interplanar travel, disadvantage on attacks against targets within, cannot charm/frighten/possess targets within. Can be reversed to trap creatures inside. Upcast duration is in hours (unit unchanged, so durationUnit null).
- note B: Material (worth at least 100 gp) is consumed. The CHA save applies only to a chosen creature type trying to enter by teleportation or interplanar travel. Disadvantage on attacks, charm/fright/possession protection and the reversible direction are not modelled.
- **upcastRows**: passes disagree
  - A: `[{"level":4,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":2,"durationUnit":null,"areaSize":null,"concentration":null},{"level":5,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":3,"durationUnit":null,"areaSize":null,"concentration":null},{"level":6,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":4,"durationUnit":null,"areaSize":null,"concentration":null},{"level":7,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":5,"durationUnit":null,"areaSize":null,"concentration":null},{"level":8,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":6,"durationUnit":null,"areaSize":null,"concentration":null},{"level":9,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":7,"durationUnit":null,"areaSize":null,"concentration":null}]` — "the duration increases by 1 hour for each slot level above 3rd"
  - B: `[{"level":4,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":2,"durationUnit":"HOUR","areaSize":null,"concentration":null},{"level":5,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":3,"durationUnit":"HOUR","areaSize":null,"concentration":null},{"level":6,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":4,"durationUnit":"HOUR","areaSize":null,"concentration":null},{"level":7,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":5,"durationUnit":"HOUR","areaSize":null,"concentration":null},{"level":8,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":6,"durationUnit":"HOUR","areaSize":null,"concentration":null},{"level":9,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":7,"durationUnit":"HOUR","areaSize":null,"concentration":null}]` — "duration increases by 1 hour for each slot level above 3rd"

## Magic Mouth (`srd_magic-mouth`)
- note A: Message of 25 words or less triggered by visual or audible conditions within 30 feet of the object (not captured).
- note B: Material (worth at least 10 gp) is consumed. Implants a message of up to 25 words in one object, triggered by visual or audible conditions within 30 feet; not modelled.
- **targetCount**: passes disagree
  - A: `1` — "Choose an object that you can see"
  - B: `null`

## Magic Weapon (`srd_magic-weapon`)
- note A: Weapon gains +1 to attack and damage rolls; the spell itself deals no damage, so no damage rows. Upcast: bonus becomes +2 at 4th-level slot and +3 at 6th-level slot; this weapon bonus cannot be expressed in upcast rows, so upcastRows is empty.
- note B: Weapon gains +1 to attack and damage rolls (+2 with a 4th-level slot or higher, +3 with a 6th-level slot or higher). This bonus applies to weapon attacks, not spell damage, so no damage row or upcast row is recorded.
- **targetCount**: passes disagree
  - A: `1` — "You touch a nonmagical weapon"
  - B: `null`

## Mass Cure Wounds (`srd_mass-cure-wounds`)
- note A: Healing adds your spellcasting ability modifier, which names no fixed ability, so no bonus row. targetCount unsure: the text states "up to six creatures" but they are chosen within a 30-foot-radius sphere (area spell). No effect on undead or constructs.
- note B: Healing also adds your spellcasting ability modifier, which names no fixed ability, so no bonus row is added. Up to six creatures chosen within the 30-foot-radius sphere (targetCount 6 and sphere both recorded). No effect on undead or constructs.
- **targetCount**: marked unsure
  - A: `6` (unsure) — "Choose up to six creatures"
  - B: `6` — "up to six creatures"

## Mass Heal (`srd_mass-heal`)
- note A: Healing is a pool of up to 700 hit points divided as the caster chooses among any number of creatures; a FLAT row requires dice, so a dice-less 700 HP pool cannot be expressed and damages is left empty (unsure). Also cures all diseases and blinded/deafened effects. No effect on undead or constructs. Target count not stated ("any number of creatures").
- note B: Restores up to 700 hit points divided as the caster chooses among any number of creatures; a dice-less flat healing pool can't be expressed as a damage row, so damages is empty. Also cures all diseases and blinded/deafened effects; no effect on undead or constructs.
- **damages**: marked unsure
  - A: `[]` (unsure)
  - B: `[]`

## Mass Suggestion (`srd_mass-suggestion`)
- note A: 9th-level duration is "a year and a day"; entered as 366 DAY (365-day year + 1 day), which is an interpretation (unsure). Creatures that cannot be charmed are immune; spell ends early for a creature when it finishes the activity or is damaged by the caster or companions.
- note B: At 9th level the duration is 'a year and a day'; recorded as 366 days, which assumes a 365-day year (unsure). Creatures that can't be charmed are immune; the spell ends for a creature damaged by the caster or companions.
- **upcastRows**: marked unsure
  - A: `[{"level":7,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":10,"durationUnit":"DAY","areaSize":null,"concentration":null},{"level":8,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":30,"durationUnit":"DAY","areaSize":null,"concentration":null},{"level":9,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":366,"durationUnit":"DAY","areaSize":null,"concentration":null}]` (unsure) — "7th-level spell slot, the duration is 10 days ... 30 days ... a year and a day"
  - B: `[{"level":7,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":10,"durationUnit":"DAY","areaSize":null,"concentration":null},{"level":8,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":30,"durationUnit":"DAY","areaSize":null,"concentration":null},{"level":9,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":366,"durationUnit":"DAY","areaSize":null,"concentration":null}]` (unsure) — "7th-level spell slot, the duration is 10 days"

## Mending (`srd_mending`)
- note A: Repairs a single break or tear no longer than 1 foot in any dimension in a touched object; cannot restore magic to magic items.
- note B: Repairs a break or tear no longer than 1 foot in any dimension; can't restore magic to an item. Target is a single break in an object rather than a creature.
- **targetCount**: passes disagree
  - A: `null`
  - B: `1` — "repairs a single break or tear in an object you touch"

## Meteor Swarm (`srd_meteor-swarm`)
- note A: Four 40-foot-radius spheres at four different points, but a creature in more than one burst is affected only once, so castQuantity is left at 1 (unsure whether it should be 4). Half damage on a successful save. Damages objects and ignites unattended flammable objects.
- note B: Four 40-foot-radius spheres at four points (castQuantity 4), but a creature in more than one burst is affected only once, so no creature takes the damage more than once (unsure whether castQuantity 4 is appropriate). Half damage on a successful save. Damages objects and ignites flammable unattended objects.
- **damages**: passes disagree; marked unsure
  - A: `[{"die":"D6","amount":20,"baseDamage":null,"damageType":"FIRE","valueSource":"FLAT","abilityRef":null,"castQuantity":1},{"die":"D6","amount":20,"baseDamage":null,"damageType":"BLUDGEONING","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` (unsure) — "20d6 fire damage and 20d6 bludgeoning damage"
  - B: `[{"die":"D6","amount":20,"baseDamage":null,"damageType":"FIRE","valueSource":"FLAT","abilityRef":null,"castQuantity":4},{"die":"D6","amount":20,"baseDamage":null,"damageType":"BLUDGEONING","valueSource":"FLAT","abilityRef":null,"castQuantity":4}]` (unsure) — "20d6 fire damage and 20d6 bludgeoning damage"

## Planar Binding (`srd_planar-binding`)
- note A: Target must be a celestial, elemental, fey, or fiend within range for the entire casting; on a failed save it is bound to serve for the duration. Upcast at 9th level is "a year and a day"; the model has no year unit, so it is recorded as 366 days (assuming a 365-day year) - marked unsure. Material jewel (1,000 gp) is consumed.
- note B: Target must be a celestial, elemental, fey, or fiend and stay within range for the whole casting. Material component (1,000 gp jewel) is consumed. The 9th-level duration is "a year and a day"; it was recorded as 366 days, which is an interpretation (the model has no YEAR unit), hence unsure.
- **upcastRows**: marked unsure
  - A: `[{"level":6,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":10,"durationUnit":"DAY","areaSize":null,"concentration":null},{"level":7,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":30,"durationUnit":"DAY","areaSize":null,"concentration":null},{"level":8,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":180,"durationUnit":"DAY","areaSize":null,"concentration":null},{"level":9,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":366,"durationUnit":"DAY","areaSize":null,"concentration":null}]` (unsure) — "10 days with a 6th-level slot, to 30 days with a 7th-level slot, to 180 days"
  - B: `[{"level":6,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":10,"durationUnit":"DAY","areaSize":null,"concentration":null},{"level":7,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":30,"durationUnit":"DAY","areaSize":null,"concentration":null},{"level":8,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":180,"durationUnit":"DAY","areaSize":null,"concentration":null},{"level":9,"dieAmount":null,"dieType":null,"flatDamage":null,"quantityOfCasts":null,"targetCount":null,"duration":366,"durationUnit":"DAY","areaSize":null,"concentration":null}]` (unsure) — "10 days with a 6th-level slot, to 30 days with a 7th-level slot, to 180 days with an 8th-level slot, and to a year and a day"

## Plane Shift (`srd_plane-shift`)
- note A: Two modes: transport you and up to eight willing creatures linking hands to another plane, or banish one unwilling creature within reach (melee spell attack, then Charisma save on a hit). targetCount left null because the count differs by mode (up to 8 willing creatures plus you, vs. 1 creature) - unsure.
- note B: Two modes: transport yourself plus up to eight willing creatures linking hands (targetCount 8 excludes the caster; unsure), or banish one unwilling creature within reach via a melee spell attack followed by a Charisma save. The attack roll and save apply only to the banish mode.
- **targetCount**: passes disagree; marked unsure
  - A: `null` (unsure)
  - B: `8` (unsure) — "up to eight willing creatures"

## Plant Growth (`srd_plant-growth`)
- note A: Two casting options: 1 action (plants in a 100-foot radius become overgrown; creatures spend 4 feet of movement per 1 foot moved; areas can be excluded) or over 8 hours (plants in a half-mile radius enriched for 1 year, yielding double food). Only the 1-action option is captured; the 8-hour casting time and half-mile area are not modelled. The 100-foot radius is recorded as SPHERE but the text only says "radius", so shape is unsure.
- note B: Two modes. 1 action: normal plants in a 100-foot radius centered on a point within range become overgrown (4 feet of movement per 1 foot); the text gives a radius but no shape, so it was left NONE (unsure). 8-hour casting: plants in a half-mile radius are enriched for 1 year and yield twice the normal food; this alternative casting time is not captured.
- **castingTime**: marked unsure
  - A: `"ACTION"` (unsure) — "action"
  - B: `"ACTION"` — "action"
- **castingTimeAmount**: marked unsure
  - A: `1` (unsure) — "action"
  - B: `1` — "action"
- **areaOfEffectShape**: passes disagree; marked unsure
  - A: `"SPHERE"` (unsure) — "100-foot radius centered on that point"
  - B: `"NONE"` (unsure)
- **areaOfEffectSize**: passes disagree; marked unsure
  - A: `100` (unsure) — "100-foot radius centered on that point"
  - B: `null` (unsure)
- **areaOfEffectSize2**: marked unsure
  - A: `null` (unsure)
  - B: `null` (unsure)

## Prismatic Spray (`srd_prismatic-spray`)
- note A: A d8 roll per target picks the ray: 10d6 fire, acid, lightning, poison or cold (half on a successful save), so damageType is null (random, not caster-chosen). Indigo restrains with follow-up CON saves leading to petrification; Violet blinds with a WIS save or plane shift; 8 means struck by two rays (roll twice more), which the row cannot express. Unsure how to model random damage type.
- note B: Each target is hit by a randomly rolled ray (d8): 10d6 fire, acid, lightning, poison or cold (one of them, half on a successful DEX save), so damageType is null because the type is random per target, not a fixed type. Indigo restrains and leads to CON saves/petrification; Violet blinds and requires a WIS save or planar banishment; 8 means struck by two rays (roll twice more), potentially dealing damage twice. None of this is captured beyond the single 10d6 row.
- **damages**: marked unsure
  - A: `[{"die":"D6","amount":10,"baseDamage":null,"damageType":null,"valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` (unsure) — "takes 10d6 fire damage on a failed save"
  - B: `[{"die":"D6","amount":10,"baseDamage":null,"damageType":null,"valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` (unsure) — "takes 10d6 fire damage on a failed save"

## Prismatic Wall (`srd_prismatic-wall`)
- note A: Area is a wall (up to 90 ft long, 30 ft high, 1 in thick) or a sphere up to 30 ft in diameter, so shape is NONE. A creature passing through the wall goes through each layer in turn, each with its own DEX save: red 10d6 fire, orange 10d6 acid, yellow 10d6 lightning, green 10d6 poison, blue 10d6 cold (half on success); rows listed per layer, unsure whether separate rows is the intended model. Indigo restrains with CON saves leading to petrification; violet blinds with WIS save or plane shift. Creatures within 20 ft that can see the wall make a CON save or are blinded for 1 minute. Layers destroyed by specific means; sheds light 100 ft bright / 100 ft dim.
- note B: Area is a wall (up to 90 ft long, 30 ft high, 1 inch thick) or alternatively a sphere up to 30 ft in diameter; recorded as NONE. A creature reaching into or passing through the wall goes through each layer, making a DEX save per layer (half damage on success): red 10d6 fire, orange 10d6 acid, yellow 10d6 lightning, green 10d6 poison, blue 10d6 cold; recorded as separate rows, but each is conditional on passing that layer and layers can be destroyed. Indigo restrains (CON saves, petrification), violet blinds (WIS save or planar banishment). Creatures that see the wall and come within 20 ft must succeed on a CON save or be blinded for 1 minute. Sheds bright light 100 ft and dim light 100 ft more. saveAbility set to DEX (the layer save); CON and WIS saves also occur.
- **saveAbility**: marked unsure; contradicts Open5e (CON)
  - A: `"DEX"` — "must make a dexterity saving throw or be affected by that layer's properties"
  - B: `"DEX"` (unsure) — "must make a dexterity saving throw or be affected by that layer's properties"
- **damages**: marked unsure; contradicts Open5e (damage_types ["fire"]); contradicts Open5e (damage_types ["fire"]); contradicts Open5e (damage_types ["fire"]); contradicts Open5e (damage_types ["fire"])
  - A: `[{"die":"D6","amount":10,"baseDamage":null,"damageType":"FIRE","valueSource":"FLAT","abilityRef":null,"castQuantity":1},{"die":"D6","amount":10,"baseDamage":null,"damageType":"ACID","valueSource":"FLAT","abilityRef":null,"castQuantity":1},{"die":"D6","amount":10,"baseDamage":null,"damageType":"LIGHTNING","valueSource":"FLAT","abilityRef":null,"castQuantity":1},{"die":"D6","amount":10,"baseDamage":null,"damageType":"POISON","valueSource":"FLAT","abilityRef":null,"castQuantity":1},{"die":"D6","amount":10,"baseDamage":null,"damageType":"COLD","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` (unsure) — "The creature takes 10d6 fire damage on a failed save"
  - B: `[{"die":"D6","amount":10,"baseDamage":null,"damageType":"FIRE","valueSource":"FLAT","abilityRef":null,"castQuantity":1},{"die":"D6","amount":10,"baseDamage":null,"damageType":"ACID","valueSource":"FLAT","abilityRef":null,"castQuantity":1},{"die":"D6","amount":10,"baseDamage":null,"damageType":"LIGHTNING","valueSource":"FLAT","abilityRef":null,"castQuantity":1},{"die":"D6","amount":10,"baseDamage":null,"damageType":"POISON","valueSource":"FLAT","abilityRef":null,"castQuantity":1},{"die":"D6","amount":10,"baseDamage":null,"damageType":"COLD","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` (unsure) — "takes 10d6 fire damage on a failed save"

## Programmed Illusion (`srd_programmed-illusion`)
- note A: The illusion must be no larger than a 30-foot cube; this is a size limit on the illusion rather than an area effect, so shape is NONE (unsure). Trigger condition must occur within 30 feet of the area; performance lasts up to 5 minutes and then goes dormant for 10 minutes. Discerned with an Intelligence (Investigation) check against spell save DC, not a saving throw.
- note B: The illusion must be no larger than a 30-foot cube; this is a size limit on the created illusion rather than an area of effect, so recorded as NONE (unsure). Triggered by a visual or audible condition within 30 feet of the area; performance lasts up to 5 minutes, then dormant 10 minutes before it can reactivate. Discerned with an Intelligence (Investigation) check against your spell save DC (not a saving throw).
- **areaOfEffectShape**: marked unsure
  - A: `"NONE"` (unsure)
  - B: `"NONE"` (unsure)
- **areaOfEffectSize**: marked unsure
  - A: `null`
  - B: `null` (unsure)

## Ray of Enfeeblement (`srd_ray-of-enfeeblement`)
- note A: On a hit the target deals only half damage with Strength-based weapon attacks; the CON save at the end of each of its turns ends the spell.
- note B: On a hit, the target deals only half damage with weapon attacks that use Strength. The CON save is made at the end of each of the target's turns to end the spell.
- **saveAbility**: contradicts Open5e (STR)
  - A: `"CON"` — "make a constitution saving throw against the spell"
  - B: `"CON"` — "it can make a constitution saving throw against the spell"

## Rope Trick (`srd_rope-trick`)
- note A: Rope up to 60 feet long; the extradimensional space holds up to eight Medium or smaller creatures. Not captured.
- note B: Extradimensional space reached by a rope up to 60 feet long holds up to eight Medium or smaller creatures; not an area of effect.
- **targetCount**: passes disagree
  - A: `1` — "You touch a length of rope"
  - B: `null`

## Sanctuary (`srd_sanctuary`)
- note A: The wisdom save is made by any creature that targets the warded creature with an attack or harmful spell, not by the warded creature itself. Spell ends if the warded creature attacks or casts a spell affecting an enemy.
- note B: The Wisdom save is made by any creature targeting the warded creature with an attack or harmful spell, not by the spell's target; marked unsure. The spell ends if the warded creature attacks or casts a spell affecting an enemy.
- **saveAbility**: marked unsure
  - A: `"WIS"` — "must first make a wisdom saving throw"
  - B: `"WIS"` (unsure) — "must first make a wisdom saving throw"

## Shapechange (`srd_shapechange`)
- note A: You assume the form of a creature with CR equal to your level or lower (not construct or undead, must have seen it); you take its statistics and hit points, keeping alignment, Int/Wis/Cha, proficiencies and class features. Excess damage carries over on reverting. You can use your action to assume a different form during the duration. Material component is a 1,500 gp jade circlet (not stated as consumed).
- note B: Assume the form of a creature with CR equal to your level or lower (not construct or undead); game statistics replaced except alignment, INT, WIS, CHA; gain the new form's hit points and Hit Dice, excess damage carries over on reverting. Can use an action to assume a different form during the duration. Material circlet is worn, not consumed.
- **saveAbility**: contradicts Open5e (CHA)
  - A: `null`
  - B: `null`

## Shillelagh (`srd_shillelagh`)
- note A: The spell deals no damage itself: it changes a held club or quarterstaff's damage die to a d8, lets you use your spellcasting ability instead of Strength for its melee attack and damage rolls (no fixed ability, so no ABILITY_MODIFIER row), and makes the weapon magical. The text states no damage type, so no damage row was added (damages marked unsure). Attacks are weapon attacks, not spell attacks. Ends if you cast it again or let go of the weapon.
- note B: Not captured: the held club or quarterstaff's damage die becomes a d8 and it becomes magical; you use your spellcasting ability instead of Strength for attack and damage rolls of melee attacks with it (spellcasting ability names no fixed ability, so no bonus row). These are weapon attacks, not spell attacks, and the text states no damage type, so no damage row was added (unsure whether a D8 weapon-damage row is wanted). Spell ends if cast again or you let go of the weapon.
- **targetCount**: passes disagree
  - A: `1` — "a club or a quarterstaff you are holding"
  - B: `null`
- **damages**: marked unsure
  - A: `[]` (unsure)
  - B: `[]` (unsure)

## Silent Image (`srd_silent-image`)
- note A: The 15-foot cube is the maximum size of the visual image created, not an area that affects creatures; recorded as CUBE 15 but marked unsure. Image is purely visual; you can use your action to move it within range. Physical interaction reveals it; a creature can use its action for an Intelligence (Investigation) check against your spell save DC to discern it.
- note B: The image can be no larger than a 15-foot cube; this is a size limit on the created image, not an area of effect, so area is NONE. Purely visual illusion; can be moved with an action; Intelligence (Investigation) check against spell save DC to discern it.
- **areaOfEffectShape**: passes disagree; marked unsure
  - A: `"CUBE"` (unsure) — "no larger than a 15-foot cube"
  - B: `"NONE"`
- **areaOfEffectSize**: passes disagree; marked unsure
  - A: `15` (unsure) — "no larger than a 15-foot cube"
  - B: `null`

## Sleep (`srd_sleep`)
- note A: No damage or healing: roll 5d8 for a hit-point pool; creatures within 20 feet of a point (area not explicitly called a sphere, so SPHERE 20 is marked unsure) fall unconscious in ascending order of current hit points until the pool runs out. Upcast: roll an additional 2d8 per slot level above 1st (7d8 at 2nd ... 21d8 at 9th); this scales the hit-point pool, not damage, so no upcast rows. Undead and creatures immune to being charmed are unaffected. Sleepers wake on damage or being shaken/slapped awake.
- note B: Area is "creatures within 20 feet of a point" (not explicitly called a sphere; recorded as a 20-foot sphere, unsure). No save and no damage: roll 5d8 for a hit-point pool of creatures affected in ascending order of current hit points; affected creatures fall unconscious. Upcast adds 2d8 to the pool per slot level above 1st (7d8 at 2nd ... 21d8 at 9th); this pool is not damage, so it is not modeled in damages/upcastRows. Undead and creatures immune to being charmed are unaffected.
- **areaOfEffectShape**: marked unsure
  - A: `"SPHERE"` (unsure) — "within 20 feet of a point you choose"
  - B: `"SPHERE"` (unsure) — "Creatures within 20 feet of a point you choose"
- **areaOfEffectSize**: marked unsure
  - A: `20` (unsure) — "within 20 feet of a point you choose"
  - B: `20` (unsure) — "Creatures within 20 feet of a point you choose"
- **areaOfEffectSize2**: marked unsure
  - A: `null`
  - B: `null` (unsure)

## Spike Growth (`srd_spike-growth`)
- note A: Area is a 20-foot radius of ground; the text names no shape (SPHERE is a best guess). The 2d4 piercing damage is dealt for every 5 feet a creature travels in the area, which the damage row cannot express. Difficult terrain and the Wisdom (Perception) check to notice the hazard are not captured.
- note B: Area is a 20-foot radius of ground; shape (sphere vs. cylinder/flat radius) is not stated, hence unsure. The 2d4 piercing damage is dealt for every 5 feet a creature moves into or within the area, which the row cannot express; the row is one instance. Spotting the hazard uses a Wisdom (Perception) check vs. spell save DC, not a saving throw.
- **areaOfEffectShape**: marked unsure
  - A: `"SPHERE"` (unsure) — "20-foot radius centered on a point"
  - B: `"SPHERE"` (unsure) — "The ground in a 20-foot radius"
- **areaOfEffectSize**: marked unsure
  - A: `20` — "20-foot radius"
  - B: `20` (unsure) — "The ground in a 20-foot radius"
- **areaOfEffectSize2**: marked unsure
  - A: `null`
  - B: `null` (unsure)

## Spirit Guardians (`srd_spirit-guardians`)
- note A: Area is spirits around you to a distance of 15 feet; the text names no shape (SPHERE is a best guess). Damage type is radiant if the caster is good or neutral, necrotic if evil, so damageType is null. Half damage on a successful save and halved speed in the area are not captured.
- note B: Damage type depends on caster alignment: radiant if good or neutral, necrotic if evil, so damageType is null. Half damage on a successful save. Affected creatures have their speed halved in the area; caster can designate any number of creatures to be unaffected.
- **areaOfEffectShape**: marked unsure
  - A: `"SPHERE"` (unsure) — "flit around you to a distance of 15 feet"
  - B: `"SPHERE"` — "flit around you to a distance of 15 feet"

## Storm of Vengeance (`srd_storm-of-vengeance`)
- note A: Area is a storm cloud of 360-foot radius affecting creatures up to 5,000 feet beneath it; modelled as a CYLINDER as a best guess. Damage happens in different rounds: round 1 2d6 thunder (CON save, deafened 5 minutes); round 2 1d6 acid; round 3 six bolts of 10d6 lightning at six chosen creatures, one bolt each, DEX save for half (castQuantity 6); round 4 2d6 bludgeoning; rounds 5-10 1d6 cold each round (repeats up to 6 times, not expressible). saveAbility records only the initial CON save; the round-3 DEX save is not captured. Difficult terrain, obscurement and other effects not captured.
- note B: Area is a storm cloud of 360-foot radius affecting creatures up to 5,000 feet beneath it; modeled as a cylinder (radius 360, height 5000), unsure. Damage occurs in different rounds while concentration is maintained: 2d6 thunder on appearance (CON save, deafened 5 minutes on failure; no damage stated on success); round 2 1d6 acid; round 3 six lightning bolts at six different creatures/objects, each 10d6 lightning with a DEX save for half (castQuantity 6); round 4 2d6 bludgeoning; rounds 5-10 1d6 cold each round (repeats not captured). The round-3 DEX save is not captured in saveAbility. Rounds 5-10 also create difficult terrain, heavy obscurement, and prevent ranged weapon attacks.
- **areaOfEffectShape**: marked unsure
  - A: `"CYLINDER"` (unsure) — "spreading to a radius of 360 feet"
  - B: `"CYLINDER"` (unsure) — "spreading to a radius of 360 feet ... no more than 5,000 feet beneath the cloud"
- **areaOfEffectSize**: marked unsure
  - A: `360` — "a radius of 360 feet"
  - B: `360` (unsure) — "spreading to a radius of 360 feet ... no more than 5,000 feet beneath the cloud"
- **areaOfEffectSize2**: marked unsure
  - A: `5000` (unsure) — "no more than 5,000 feet beneath the cloud"
  - B: `5000` (unsure) — "spreading to a radius of 360 feet ... no more than 5,000 feet beneath the cloud"
- **damages**: marked unsure; contradicts Open5e (damage_types ["thunder"]); contradicts Open5e (damage_types ["thunder"]); contradicts Open5e (damage_types ["thunder"]); contradicts Open5e (damage_types ["thunder"])
  - A: `[{"die":"D6","amount":2,"baseDamage":null,"damageType":"THUNDER","valueSource":"FLAT","abilityRef":null,"castQuantity":1},{"die":"D6","amount":1,"baseDamage":null,"damageType":"ACID","valueSource":"FLAT","abilityRef":null,"castQuantity":1},{"die":"D6","amount":10,"baseDamage":null,"damageType":"LIGHTNING","valueSource":"FLAT","abilityRef":null,"castQuantity":6},{"die":"D6","amount":2,"baseDamage":null,"damageType":"BLUDGEONING","valueSource":"FLAT","abilityRef":null,"castQuantity":1},{"die":"D6","amount":1,"baseDamage":null,"damageType":"COLD","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` (unsure) — "2d6 thunder damage ... 1d6 acid ... 10d6 lightning ... 2d6 bludgeoning ... 1d6 cold"
  - B: `[{"die":"D6","amount":2,"baseDamage":null,"damageType":"THUNDER","valueSource":"FLAT","abilityRef":null,"castQuantity":1},{"die":"D6","amount":1,"baseDamage":null,"damageType":"ACID","valueSource":"FLAT","abilityRef":null,"castQuantity":1},{"die":"D6","amount":10,"baseDamage":null,"damageType":"LIGHTNING","valueSource":"FLAT","abilityRef":null,"castQuantity":6},{"die":"D6","amount":2,"baseDamage":null,"damageType":"BLUDGEONING","valueSource":"FLAT","abilityRef":null,"castQuantity":1},{"die":"D6","amount":1,"baseDamage":null,"damageType":"COLD","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` (unsure) — "2d6 thunder damage; 1d6 acid damage; 10d6 lightning damage; 2d6 bludgeoning damage; 1d6 cold damage"

## Sunburst (`srd_sunburst`)
- note A: Area is a 60-foot radius; the text names no shape (SPHERE is a best guess). Blinded for 1 minute on a failed save with repeat saves, half damage on success, disadvantage for undead and oozes, and dispelling magical darkness are not captured.
- note B: Half damage on a successful save; blinded for 1 minute on a failure (repeat CON save at end of each turn); undead and oozes have disadvantage. Dispels spell-created darkness in the area.
- **areaOfEffectShape**: marked unsure
  - A: `"SPHERE"` (unsure) — "flashes in a 60-foot radius"
  - B: `"SPHERE"` — "in a 60-foot radius centered on a point"

## Symbol (`srd_symbol`)
- note A: The caster chooses one of eight glyph effects when inscribing; the save ability depends on the option (Death/Discord/Pain: CON; Fear/Sleep/Stunning: WIS; Hopelessness: CHA; Insanity: INT). saveAbility CON and the 10d10 necrotic damage row apply only to the Death option (half damage on a successful save). Once triggered, the glyph fills the 60-foot-radius sphere with dim light for 10 minutes, then the spell ends; creatures entering or ending turns in the sphere are also targeted. The glyph itself covers at most a 10-foot-diameter surface area; an object-held glyph breaks if moved more than 10 feet. Finding the glyph requires an Intelligence (Investigation) check against spell save DC. Conditions (frightened, incapacitated, unconscious, stunned, etc.) not captured.
- note B: Duration is 'until dispelled or triggered'; once triggered, the glyph sheds dim light in a 60-foot-radius sphere for 10 minutes, then the spell ends. Glyph covers a surface area no larger than 10 feet in diameter (or is inscribed in an object); area fields record the 60-foot-radius triggered sphere whose creatures are targeted. Effect is chosen at casting from eight options with different saves: Death (CON, 10d10 necrotic, half on success), Discord (CON), Fear (WIS), Hopelessness (CHA), Insanity (INT), Pain (CON), Sleep (WIS), Stunning (WIS); saveAbility left null because it depends on the chosen option. The damage row applies only to the Death option. Glyph found with Intelligence (Investigation) check vs spell save DC; custom triggers.
- **areaOfEffectShape**: marked unsure
  - A: `"SPHERE"` — "60-foot-radius sphere"
  - B: `"SPHERE"` (unsure) — "filling a 60-foot-radius sphere"
- **areaOfEffectSize**: marked unsure
  - A: `60` — "60-foot-radius sphere"
  - B: `60` (unsure) — "filling a 60-foot-radius sphere"
- **areaOfEffectSize2**: marked unsure
  - A: `null`
  - B: `null` (unsure)
- **saveAbility**: passes disagree; marked unsure
  - A: `"CON"` (unsure) — "must make a constitution saving throw"
  - B: `null` (unsure)
- **damages**: marked unsure
  - A: `[{"die":"D10","amount":10,"baseDamage":null,"damageType":"NECROTIC","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` (unsure) — "10d 10 necrotic damage on a failed save"
  - B: `[{"die":"D10","amount":10,"baseDamage":null,"damageType":"NECROTIC","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` (unsure) — "taking 10d 10 necrotic damage"

## Teleport (`srd_teleport`)
- note A: Targets are you plus up to eight willing creatures, or instead a single object that fits in a 10-foot cube (the cube is a size limit, not an area of effect); targetCount 8 is the maximum number of other creatures. Arrival is determined by a d100 familiarity table (table not included in text). On a Mishap each teleporting creature takes 3d10 force damage and the table is rerolled (can repeat); this random conditional damage is not captured as a damage row. Off Target distance is 1d10 x 1d10 percent of the distance traveled.
- note B: Transports the caster plus up to eight willing creatures (targetCount 8 excludes the caster), or alternatively a single object that fits in a 10-foot cube. Destination on the same plane; outcome determined by DM rolling d100 on a familiarity table (not included in text). Mishap result deals 3d10 force damage to each teleporting creature (possibly repeatedly); this is random/conditional, so it is not recorded as a damage row. Off target distance is 1d10 x 1d10 percent of travel distance.
- **targetCount**: marked unsure
  - A: `8` (unsure) — "up to eight willing creatures"
  - B: `8` — "you and up to eight willing creatures"
- **damages**: marked unsure; contradicts Open5e (damage_roll 3d10)
  - A: `[]`
  - B: `[]` (unsure)

## Tongues (`srd_tongues`)
- note A: Single touched creature (no explicit target count stated). The target understands any spoken language, and creatures that know a language understand what it says.
- **targetCount**: passes disagree
  - A: `null`
  - B: `1` — "the creature you touch"

## True Resurrection (`srd_true-resurrection`)
- note A: Restores a creature dead no longer than 200 years (not of old age) to life with all its hit points; full restoration is not expressible as a healing dice row, so damages is empty. Also closes wounds, neutralizes poison, cures diseases, lifts curses, replaces organs and limbs, and can create a new body (you must speak the creature's name), which appears within 10 feet of you.
- note B: Restores a creature dead no longer than 200 years (not from old age) to life with all its hit points; full restoration is not expressible as a healing dice row. Also cures poison, diseases, curses, restores organs/limbs, and can create a new body. Material diamonds worth 25,000 gp consumed.
- **targetCount**: passes disagree
  - A: `null`
  - B: `1` — "You touch a creature"

## True Seeing (`srd_true-seeing`)
- note A: Single willing touched creature (no explicit target count stated). It gains truesight, notices magically hidden secret doors, and can see into the Ethereal Plane, all out to 120 feet.
- note B: Grants truesight, notices magically hidden secret doors, and sees into the Ethereal Plane, all out to 120 feet.
- **targetCount**: passes disagree
  - A: `null`
  - B: `1` — "the willing creature you touch"

## Weird (`srd_weird`)
- note A: Initial Wisdom save or frightened for the duration. The 4d10 psychic damage is recurring: at the start of each of a frightened creature's turns it must succeed on another Wisdom save or take the damage; on a success the spell ends for that creature. Row kept as the per-trigger damage; marked unsure because it is ongoing rather than on-cast damage.
- note B: On a failed initial save a creature is frightened for the duration. The 4d10 psychic damage is not dealt on casting: it recurs at the start of each of a frightened creature's turns unless it succeeds on another Wisdom save, and a successful save ends the spell for that creature.
- **damages**: marked unsure
  - A: `[{"die":"D10","amount":4,"baseDamage":null,"damageType":"PSYCHIC","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` (unsure) — "take 4d10 psychic damage"
  - B: `[{"die":"D10","amount":4,"baseDamage":null,"damageType":"PSYCHIC","valueSource":"FLAT","abilityRef":null,"castQuantity":1}]` — "take 4d10 psychic damage"

## Word of Recall (`srd_word-of-recall`)
- note A: targetCount unsure: text says 'you and up to five willing creatures', i.e. up to five others plus the caster (six creatures total); recorded 5. Requires a previously designated sanctuary, set by casting the spell in a location dedicated to your deity; not captured.
- note B: targetCount unsure: text says 'you and up to five willing creatures', so 5 other creatures plus the caster (6 total). Requires a previously designated sanctuary (designated by casting in a location dedicated to your deity); otherwise no effect.
- **targetCount**: marked unsure
  - A: `5` (unsure) — "You and up to five willing creatures"
  - B: `5` (unsure) — "You and up to five willing creatures"

## Class lists

Written by build-seed.mjs from class-lists.json (the SRD 5.1 base class spell lists), validated against the
snapshot's wider `classes` field, which also carries subclass spells. Artificer has no list and gets no seeded spells.

### Spells per class

- bard: 112 (by level -- 0: 9, 1: 20, 2: 19, 3: 15, 4: 8, 5: 16, 6: 7, 7: 10, 8: 5, 9: 3)
- cleric: 105 (by level -- 0: 7, 1: 15, 2: 17, 3: 19, 4: 8, 5: 13, 6: 10, 7: 8, 8: 4, 9: 4)
- druid: 105 (by level -- 0: 7, 1: 16, 2: 17, 3: 12, 4: 15, 5: 14, 6: 9, 7: 5, 8: 6, 9: 4)
- paladin: 31 (by level -- 1: 11, 2: 8, 3: 6, 4: 3, 5: 3)
- ranger: 37 (by level -- 1: 11, 2: 11, 3: 9, 4: 4, 5: 2)
- sorcerer: 120 (by level -- 0: 14, 1: 17, 2: 21, 3: 20, 4: 10, 5: 11, 6: 9, 7: 8, 8: 5, 9: 5)
- warlock: 64 (by level -- 0: 7, 1: 7, 2: 10, 3: 11, 4: 4, 5: 4, 6: 7, 7: 4, 8: 5, 9: 5)
- wizard: 204 (by level -- 0: 14, 1: 27, 2: 31, 3: 28, 4: 23, 5: 23, 6: 19, 7: 15, 8: 12, 9: 12)

### Left out as subclass-only

On the snapshot's list of the class, not on its base list.

- bard (0)
- cleric (37): Arcane Eye (4), Barkskin (2), Blink (3), Burning Hands (1), Call Lightning (3), Charm Person (1), Confusion (4), Dimension Door (4), Disguise Self (1), Divine Favor (1), Dominate Beast (4), Dominate Person (5), Faerie Fire (1), Flaming Sphere (2), Fog Cloud (1), Gust of Wind (2), Hold Monster (5), Ice Storm (4), Identify (1), Magic Weapon (2), Mirror Image (2), Modify Memory (5), Nondetection (3), Pass without Trace (2), Plant Growth (3), Polymorph (4), Scorching Ray (2), Shatter (2), Sleet Storm (3), Speak with Animals (1), Spike Growth (2), Stoneskin (4), Suggestion (2), Thunderwave (1), Tree Stride (5), Wall of Fire (4), Wind Wall (3)
- druid (21): Acid Arrow (2), Blur (2), Cloudkill (5), Cone of Cold (5), Create Food and Water (3), Darkness (2), Divination (4), Dream (5), Gaseous Form (3), Greater Invisibility (4), Haste (3), Invisibility (2), Lightning Bolt (3), Mirror Image (2), Misty Step (2), Passwall (5), Silence (2), Slow (3), Spider Climb (2), Stinking Cloud (3), Web (2)
- ranger (0)
- sorcerer (0)
- warlock (24): Black Tentacles (4), Blindness/Deafness (2), Blink (3), Burning Hands (1), Calm Emotions (2), Clairvoyance (3), Command (1), Detect Thoughts (2), Dominate Beast (4), Dominate Person (5), Faerie Fire (1), Fire Shield (4), Flame Strike (5), Greater Invisibility (4), Hallow (5), Hideous Laughter (1), Plant Growth (3), Scorching Ray (2), Seeming (5), Sending (3), Sleep (1), Stinking Cloud (3), Telekinesis (5), Wall of Fire (4)
- wizard (0)

### Exceptions

On the base list although the snapshot's list of the class lacks it.

- druid: Plane Shift -- On the SRD 5.1 druid spell list (7th level); the Open5e snapshot's druid list lacks it.

### Spells without a class

None: every seeded spell is on at least one class list.
