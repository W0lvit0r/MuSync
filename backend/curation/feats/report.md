# Feats curation report: pass1 vs pass2

Every feat is listed (spec D9). **DISAGREE** = the passes' mechanics differ; **UNSURE** = a pass flagged it.

## Actor
- **A:** You are a practiced performer and impersonator: your Charisma rises by 1, you are better at passing yourself off as someone else, and you can imitate voices and sounds.
  - *Ability Score Increase*: choose ABILITY CHA SCORE_INCREASE pick 1 — Increase your Charisma score by 1, to a maximum of 20. _(note: Declared only; the increase is not applied (feats D19).)_
  - *Impersonation*: text — While you are trying to pass yourself off as a different person, you have advantage on Charisma (Deception) and Charisma (Performance) checks. _(note: Conditional advantage on two skill checks (only while impersonating) can't be expressed; left as text (S0/D16).)_
  - *Mimicry*: text — You can imitate another person's speech or the sounds made by other creatures, provided you have heard the person speak or the creature make the sound for at least 1 minute. A listener who succeeds on a Wisdom (Insight) check contested by your Charisma (Deception) check realizes the sound is faked. _(note: Contested-check mechanic is text only.)_
  - feat note: Situational advantage and the mimicry contest are not modelled; the +1 Charisma is a declared ABILITY selection.

## Alert — **DISAGREE**
- **A:** Always watchful, you gain +5 to initiative, can't be surprised while conscious, and unseen creatures gain no advantage on attacks against you for being hidden.
  - *Initiative Bonus*: ADJUSTABLE_VALUE INITIATIVE BONUS FLAT 5 — You gain a +5 bonus to initiative.
  - *Ever Ready*: text — You can't be surprised while you are conscious. _(note: Immunity to surprise isn't a condition in the model; text only.)_
  - *No Blind Spots*: text — Other creatures don't gain advantage on attack rolls against you as a result of being unseen by you. _(note: Denying advantage to unseen attackers can't be expressed; text only.)_
  - feat note: Only the +5 initiative is modelled; surprise immunity and the unseen-attacker rule stay as text.
- **B:** Always watchful, you gain +5 to initiative, you can't be surprised while conscious, and unseen attackers gain no advantage against you.
  - *Initiative Bonus*: ADJUSTABLE_VALUE INITIATIVE BONUS FLAT 5 — You gain a +5 bonus to initiative.
  - *Ever Ready*: text — You can't be surprised while you are conscious, and creatures you can't see don't gain advantage on attack rolls against you for being hidden from you. _(note: Immunity to surprise and denying hidden attackers advantage can't be expressed (surprise is not a condition in the model); kept as text.)_

## Athlete
- **A:** Physical training raises your Strength or Dexterity by 1 and makes you better at standing up, climbing and jumping.
  - *Ability Score Increase*: choose ABILITY DEX/STR SCORE_INCREASE pick 1 — Increase your Strength or Dexterity score by 1, to a maximum of 20. _(note: Declared only; the increase is not applied (feats D19).)_
  - *Quick to Rise*: text — When you are prone, standing up costs only 5 feet of your movement.
  - *Climber*: text — Climbing doesn't cost you extra movement. _(note: Not modelled as a climbing speed: the feat removes the extra movement cost but grants no climb speed. Text only.)_
  - *Running Jump*: text — You can make a running long jump or a running high jump after moving only 5 feet on foot, rather than 10 feet.
  - feat note: Movement-cost changes can't be expressed; left as text. The +1 is a declared ABILITY selection (STR or DEX).

## Charger — **DISAGREE** — UNSURE
- **A:** When you Dash, you can follow up with a bonus-action melee attack or shove, gaining extra damage or push if you charged in a straight line first.
  - *Charge*: text — When you use your action to Dash, you can use a bonus action to make one melee weapon attack or to shove a creature. If you moved at least 10 feet in a straight line immediately before taking this bonus action, you either gain a +5 bonus to the attack's damage roll (if you chose to attack and hit) or push the target up to 10 feet away from you (if you chose to shove and succeeded). _(note: A bonus-action attack that depends on the Dash action and on straight-line movement, plus a conditional damage rider, can't be expressed; text only (D16).)_
  - feat note: Entirely conditional attack riders; nothing modelled beyond text.
- **B:** When you take the Dash action, you can follow up with a melee weapon attack or a shove as a bonus action, hitting harder or shoving farther after a straight-line run.
  - *Charge*: action BONUS_ACTION — When you use your action to Dash, you can use a bonus action to make one melee weapon attack or to shove a creature. If you moved at least 10 feet in a straight line right before this bonus action, you either gain +5 to the attack's damage roll (if you attacked and hit) or push the target up to 10 feet away from you (if you shoved and succeeded). _(note: The bonus action is listed as a non-attack action; its trigger (Dash) and the +5 damage / 10-foot push rider are conditional and can't be expressed, so they are text only. The attack itself uses the character's weapon.)_
  - feat note: Unsure whether a descriptive non-attack bonus action should be listed at all, or the whole feat left as text.

## Crossbow Expert — **DISAGREE** — UNSURE
- **A:** Thanks to extensive crossbow practice, you ignore the loading property of crossbows, shoot well at close range, and can fire a hand crossbow as a bonus action.
  - *Quick Loading*: text — You ignore the loading property of crossbows you are proficient with. _(note: Weapon-property change; text only (D16).)_
  - *Close-Quarters Shooting*: text — Being within 5 feet of a hostile creature doesn't impose disadvantage on your ranged attack rolls. _(note: Removal of a situational disadvantage can't be expressed; text only.)_
  - *Hand Crossbow Follow-Up*: text — When you use the Attack action and attack with a one-handed weapon, you can use a bonus action to attack with a hand crossbow you are holding. _(note: Conditional bonus-action attack; text only (D16).)_
  - feat note: All three benefits are weapon-property changes or conditional attack rules; text only.
- **B:** Extensive crossbow practice lets you ignore the loading property, shoot at close range without disadvantage, and fire a hand crossbow as a bonus action after attacking with a one-handed weapon.
  - *Quick Loading*: text — You ignore the loading property of crossbows you are proficient with. _(note: Weapon-property change can't be expressed; text only.)_
  - *Point-Blank Shooting*: text — Being within 5 feet of a hostile creature doesn't impose disadvantage on your ranged attack rolls. _(note: Removal of the close-range disadvantage can't be expressed; text only.)_
  - *Off-Hand Crossbow*: action BONUS_ACTION — When you take the Attack action and attack with a one-handed weapon, you can use a bonus action to attack with a loaded hand crossbow you are holding. _(note: Listed as a non-attack bonus action; the attack itself comes from the character's hand crossbow, and its Attack-action trigger is text only.)_
  - feat note: All three benefits are weapon-property changes or conditional rules the model can't hold. Unsure whether the bonus action should be listed as an action or left as text.

## Defensive Duelist — **DISAGREE** — UNSURE
- **A:** requires MIN_ABILITY 13 DEX · While wielding a finesse weapon you are proficient with, you can use your reaction to add your proficiency bonus to your AC against a melee attack that would hit you.
  - *Parry*: text — When a creature you can see hits you with a melee attack while you are wielding a finesse weapon you are proficient with, you can use your reaction to add your proficiency bonus to your AC for that attack, which may cause it to miss. _(note: Reaction trigger and a temporary, per-attack AC bonus can't be expressed; text only (D16). No REACTION action added, to avoid approximating the trigger.)_
  - feat note: Prerequisite is Dexterity 13 or higher. The reaction is text only.
- **B:** requires MIN_ABILITY 13 DEX · While holding a finesse weapon you are proficient with, you can use your reaction to add your proficiency bonus to your AC against a melee attack that would hit you.
  - *Parry*: action REACTION — When a creature hits you with a melee attack while you are wielding a finesse weapon you are proficient with, you can use your reaction to add your proficiency bonus to your AC for that attack, possibly turning the hit into a miss. _(note: The reaction trigger and the one-attack AC bonus can't be expressed (no reaction triggers, and an AC modification would be permanent); listed as a non-attack reaction with text only.)_
  - feat note: Unsure whether the reaction should be listed as an action or left purely as text.

## Dual Wielder
- **A:** You master fighting with a weapon in each hand: +1 AC while dual-wielding melee weapons, two-weapon fighting with non-light weapons, and drawing or stowing two weapons at once.
  - *Dual Defense*: text — While you are wielding a separate melee weapon in each hand, you gain a +1 bonus to AC. _(note: Conditional AC bonus (only while wielding two melee weapons); not modelled as a permanent ARMOR_CLASS bonus to avoid approximating (D16).)_
  - *Heavier Off-Hand*: text — You can use two-weapon fighting even when the one-handed melee weapons you are wielding aren't light. _(note: Weapon-property rule change; text only (D16).)_
  - *Quick Draw*: text — You can draw or stow two one-handed weapons when you would normally be able to draw or stow only one.
  - feat note: The +1 AC is conditional and kept as text; nothing else is expressible.

## Dungeon Delver — **DISAGREE**
- **A:** You are practiced at spotting the hidden dangers of dungeons: secret doors, traps and the harm they deal.
  - *Keen Eye for Secret Doors*: text — You have advantage on Wisdom (Perception) and Intelligence (Investigation) checks you make to find secret doors.
  - *Trap Resilience*: text — You have advantage on saving throws made to avoid or resist traps, and you have resistance to damage dealt by traps.
  - *Steady Search*: text — Searching for traps no longer slows you: you can do it while traveling at a normal pace instead of only at a slow pace.
  - feat note: All text (S0/D16): situational advantage on Perception/Investigation checks (secret doors only), advantage on saves against traps, resistance to trap damage and the travel-pace rule can't be expressed by the model.
- **B:** You are practiced at spotting and surviving the hidden dangers of dungeons: secret doors, traps, and ambushes while moving quickly.
  - *Detect Secret Doors*: text — You have advantage on Wisdom (Perception) and Intelligence (Investigation) checks made to find secret doors.
  - *Trap Evasion*: text — You have advantage on saving throws made to avoid or resist traps.
  - *Trap Resistance*: text — You have resistance to the damage dealt by traps.
  - *Alert at a Fast Pace*: text — While traveling at a fast pace, you can still search for traps normally, without the usual -5 penalty to your passive Wisdom (Perception) score.
  - feat note: Text only. The model can't hold situational advantage on specific checks (secret doors) or on saves against traps, resistance to trap damage, or the waived fast-pace passive Perception penalty (S0 / D16).

## Durable
- **A:** Tough and hardy, you raise your Constitution by 1 and recover more reliably when you spend Hit Dice.
  - *Constitution Increase*: choose ABILITY CON SCORE_INCREASE pick 1 — Increase your Constitution score by 1, to a maximum of 20.
  - *Hardy Recovery*: text — Whenever you roll a Hit Die to regain hit points, you regain at least twice your Constitution modifier (minimum 2).
  - feat note: The ability increase is declared only (D19). The minimum-healing floor on Hit Dice rolls can't be expressed; it stays text.

## Elemental Adept
- **A:** repeatable · requires SPELLCASTING · Choose acid, cold, fire, lightning or thunder. Your spells of that damage type push through resistance and never roll lower than 2 per damage die. Can be taken again for a different type.
  - *Damage Type*: choose OPTIONS pick 1 {5 options: 5× (text)} — Choose one damage type. Spells you cast ignore resistance to that type, and when you roll damage of that type for a spell, any 1 on a damage die counts as a 2. _(note: When the feat is taken again, a different damage type must be chosen; the model can't enforce that across instances.)_
  - feat note: Repeatable per the PHB, each time with a different damage type. Ignoring resistance and the reroll-floor on damage dice are not expressible; option text only.

## Grappler (SRD) — UNSURE
- **A:** requires MIN_ABILITY 13 STR · You've developed the skills necessary to hold your own in close-quarters grappling. You gain the following benefits:
  - *Grapple Advantage*: text — You have advantage on attack rolls against a creature you are grappling. _(note: Conditional advantage on attack rolls isn't expressible; text only.)_
  - *Pin*: action ACTION — You can use your action to try to pin a creature grappled by you. The creature makes a Strength or Dexterity saving throw against your maneuver DC. On a failure, you and the creature are both restrained until the grapple ends. _(note: The restrained outcome applies to both creatures only on a failed save, so no RESTRAINED condition passive is attached.)_
  - feat note: SRD text used verbatim as given. Note: the given pin wording (save against a maneuver DC) differs from the 2014 PHB, where you make another grapple check to pin; the owner should confirm which wording to keep.

## Great Weapon Master — UNSURE
- **A:** You have trained to swing heavy weapons with brutal force, earning follow-up strikes and the option to trade accuracy for damage.
  - *Cleaving Strike*: action BONUS_ACTION — On your turn, when you score a critical hit with a melee weapon or drop a creature to 0 hit points with one, you can make one melee weapon attack as a bonus action.
  - *Power Attack*: text — Before you make a melee attack with a heavy weapon you are proficient with, you may take a -5 penalty to the attack roll. If the attack hits, it deals an extra 10 damage.
  - feat note: The bonus-action attack's trigger is text only, and it is modelled as a non-attack action since weapon damage isn't fixed. The -5/+10 option is a conditional attack rider the model can't express; text only.

## Healer
- **A:** You are a capable medic, able to use a healer's kit to stabilize and restore wounded creatures quickly.
  - *Stabilizing Care*: text — When you stabilize a dying creature with a healer's kit, that creature also regains 1 hit point.
  - *Battlefield Medic*: action ACTION — As an action, spend one use of a healer's kit to tend a creature, restoring 1d6 + 4 hit points plus a number equal to the creature's maximum Hit Dice. A creature can't benefit from this again until it finishes a short or long rest.
  - feat note: Healing is text only: the model's HEALING damage workaround would need an attack action and can't add the target's Hit Dice, so it isn't approximated. The once-per-rest limit is per target creature, not a use pool, so no uses are set. Healer's kit uses are not tracked.

## Heavily Armored
- **A:** requires PROFICIENCY MEDIUM_ARMOR · You have trained to wear the heaviest armor. Your Strength increases by 1 and you gain proficiency with heavy armor.
  - *Strength Increase*: choose ABILITY STR SCORE_INCREASE pick 1 — Increase your Strength score by 1, to a maximum of 20.
  - *Heavy Armor Training*: text — You gain proficiency with heavy armor.
  - feat note: The ability increase is declared only (D19). Fixed heavy armor proficiency can't be expressed (S0/D16); text only.

## Heavy Armor Master
- **A:** requires PROFICIENCY HEAVY_ARMOR · Training that lets you shrug off ordinary weapon blows while in heavy armor. Raises Strength by 1 and reduces nonmagical bludgeoning, piercing and slashing damage by 3 while you wear heavy armor.
  - *Ability Score Increase*: choose ABILITY STR SCORE_INCREASE pick 1 — Increase your Strength score by 1, to a maximum of 20. _(note: Declared only; the increase is not applied to the sheet (feats D19).)_
  - *Heavy Armor Damage Reduction*: text — While you are wearing heavy armor, any bludgeoning, piercing or slashing damage you take from nonmagical weapons is reduced by 3. _(note: Conditional flat damage reduction (heavy armor worn, nonmagical weapon damage) is not expressible in the model; left as text (S0/D16).)_
  - feat note: Damage reduction is text only; the model has no damage-reduction modification.

## Inspiring Leader
- **A:** requires MIN_ABILITY 13 CHA · A rousing speech of ten minutes grants up to six friendly creatures, yourself included, temporary hit points equal to your level plus your Charisma modifier.
  - *Inspiring Speech*: text — Spend 10 minutes giving an inspiring speech. Choose up to six friendly creatures, which may include you, within 30 feet that can see or hear you and understand you. Each gains temporary hit points equal to your level + your Charisma modifier. A creature can't benefit again until it finishes a short or long rest. _(note: Temporary hit points, the 10-minute casting time and the per-creature rest limit are not expressible (no temp-HP effect, no minute-long action type, and the limit is per target rather than a use pool); left as text.)_
  - feat note: Speech kept as text; no uses modelled because the limit applies per recipient, not to you.

## Keen Mind
- **A:** A sharp, orderly mind. Raises Intelligence by 1 and gives you an unfailing sense of north, of the hours until the next sunrise or sunset, and perfect recall of the past month.
  - *Ability Score Increase*: choose ABILITY INT SCORE_INCREASE pick 1 — Increase your Intelligence score by 1, to a maximum of 20. _(note: Declared only; the increase is not applied to the sheet (feats D19).)_
  - *Keen Mind*: text — You always know which direction is north, and you always know how many hours remain until the next sunrise or sunset. You can accurately recall anything you have seen or heard within the past month.

## Lightly Armored
- **A:** Training in wearing light armor. Raises Strength or Dexterity by 1 and grants proficiency with light armor.
  - *Ability Score Increase*: choose ABILITY DEX/STR SCORE_INCREASE pick 1 — Increase your Strength or Dexterity score by 1, to a maximum of 20. _(note: Declared only; the increase is not applied to the sheet (feats D19).)_
  - *Light Armor Proficiency*: text — You gain proficiency with light armor. _(note: Fixed armor proficiency is not expressible in the model; left as text (S0/D16).)_
  - feat note: Light armor proficiency is text only (fixed armor proficiencies can't be modelled).

## Linguist
- **A:** A student of languages and codes. Raises Intelligence by 1, teaches three languages of your choice, and lets you write ciphers that others struggle to break.
  - *Ability Score Increase*: choose ABILITY INT SCORE_INCREASE pick 1 — Increase your Intelligence score by 1, to a maximum of 20. _(note: Declared only; the increase is not applied to the sheet (feats D19).)_
  - *Languages*: choose PROFICIENCY LANGUAGE pick 3 — You learn three languages of your choice.
  - *Ciphers*: text — You can devise written ciphers. Others can't decipher one unless you teach them, they succeed on an Intelligence check with a DC equal to your Intelligence score + your proficiency bonus, or they use magic to decipher it. _(note: The cipher DC (Intelligence score + proficiency bonus) is not expressible; left as text.)_

## Lucky — UNSURE
- **A:** Fortune favors you. You have 3 luck points, regained on a long rest, each letting you roll an extra d20 for your own d20 test or against an attack roll made at you.
  - *Luck Points*: uses FLAT 3/LONG_REST + action FREE_ACTION + action FREE_ACTION — You have 3 luck points. When you make an attack roll, ability check or saving throw, spend one to roll an additional d20 after rolling but before the outcome, then choose which d20 to use. When attacked, spend one to roll a d20 and choose whether the attacker uses it. You regain spent points on a long rest. _(note: The extra-d20 mechanic itself is text; the actions only track spending the 3 points. The PHB costs no action or reaction, so FREE_ACTION is used. Rule that two creatures spending luck on the same roll cancel each other is text only.)_
  - feat note: Luck points modelled as a 3-use pool regained on a long rest; the reroll effect is not expressible.

## Mage Slayer
- **A:** Practiced at fighting spellcasters: punish nearby casting with a reaction attack, disrupt concentration, and resist spells cast by creatures next to you.
  - *Punish Casting*: text — When a creature within 5 feet of you casts a spell, you can use your reaction to make a melee weapon attack against that creature. _(note: Reaction trigger with a weapon attack is not expressible; left as text (S0/D16).)_
  - *Disrupt Concentration*: text — When you damage a creature that is concentrating on a spell, it has disadvantage on the saving throw it makes to maintain its concentration. _(note: Conditional rider on your damage is not expressible; left as text.)_
  - *Close-Range Spell Defense*: text — You have advantage on saving throws against spells cast by creatures within 5 feet of you. _(note: Advantage on saves against nearby spells is not expressible (only condition-based advantage exists); left as text.)_
  - feat note: All three benefits are text only: a reaction trigger, a concentration-save rider and situational save advantage.

## Magic Initiate — **DISAGREE** — UNSURE
- **A:** Choose a class: bard, cleric, druid, sorcerer, warlock or wizard. You learn two cantrips and one 1st-level spell from its list, casting that spell once per long rest, using the class's spellcasting ability.
  - *Spell List*: choose OPTIONS pick 1 {6 options: (uses FLAT 1/LONG_REST + choose ABILITY CHA SPELLCASTING pick 1 + choose SPELLS lvl0 bard pick 2 + choose SPELLS lvl1 bard pick 1), (uses FLAT 1/LONG_REST + choose ABILITY CHA SPELLCASTING pick 1 + choose SPELLS lvl0 sorcerer pick 2 + choose SPELLS lvl1 sorcerer pick 1), (uses FLAT 1/LONG_REST + choose ABILITY CHA SPELLCASTING pick 1 + choose SPELLS lvl0 warlock pick 2 + choose SPELLS lvl1 warlock pick 1), (uses FLAT 1/LONG_REST + choose ABILITY INT SPELLCASTING pick 1 + choose SPELLS lvl0 wizard pick 2 + choose SPELLS lvl1 wizard pick 1), (uses FLAT 1/LONG_REST + choose ABILITY WIS SPELLCASTING pick 1 + choose SPELLS lvl0 cleric pick 2 + choose SPELLS lvl1 cleric pick 1), (uses FLAT 1/LONG_REST + choose ABILITY WIS SPELLCASTING pick 1 + choose SPELLS lvl0 druid pick 2 + choose SPELLS lvl1 druid pick 1)} — Choose the class whose spell list you learn from: bard, cleric, druid, sorcerer, warlock or wizard. _(note: Each option carries uses (FLAT 1, LONG_REST) for the free casting of the chosen 1st-level spell; the model can't tie that limit to the picked spell itself.)_
  - feat note: Once-per-long-rest casting of the chosen 1st-level spell is modelled as a FLAT 1 / LONG_REST use on each class option; the link between that use and the picked spell, and 'cast at its lowest level', remain text.
- **B:** Pick a class among bard, cleric, druid, sorcerer, warlock or wizard. Learn two of its cantrips and one of its 1st-level spells, which you can cast once per long rest without a slot.
  - *Spell List*: choose OPTIONS pick 1 {6 options: (choose ABILITY CHA SPELLCASTING pick 1 + choose SPELLS lvl0 bard pick 2 + choose SPELLS lvl1 bard pick 1), (choose ABILITY CHA SPELLCASTING pick 1 + choose SPELLS lvl0 sorcerer pick 2 + choose SPELLS lvl1 sorcerer pick 1), (choose ABILITY CHA SPELLCASTING pick 1 + choose SPELLS lvl0 warlock pick 2 + choose SPELLS lvl1 warlock pick 1), (choose ABILITY INT SPELLCASTING pick 1 + choose SPELLS lvl0 wizard pick 2 + choose SPELLS lvl1 wizard pick 1), (choose ABILITY WIS SPELLCASTING pick 1 + choose SPELLS lvl0 cleric pick 2 + choose SPELLS lvl1 cleric pick 1), (choose ABILITY WIS SPELLCASTING pick 1 + choose SPELLS lvl0 druid pick 2 + choose SPELLS lvl1 druid pick 1)} — Choose the class whose spell list you learn from: bard, cleric, druid, sorcerer, warlock or wizard. Its spellcasting ability applies to these spells. _(note: The free once-per-long-rest casting of the chosen 1st-level spell (lowest level, no slot) can't be tied to a picked spell, so it stays as option text; option uses were not added to avoid a use pool with no linked spell.)_
  - feat note: The 1/long-rest free casting of the chosen 1st-level spell is text only: the model can't attach limited access to a spell picked through a SPELLS selection. Casting it with spell slots you already have is also text.

## Martial Adept — UNSURE
- **A:** You learn two Battle Master maneuvers and gain one d6 superiority die, regained on a short or long rest. Maneuver save DC is 8 + your proficiency bonus + your Strength or Dexterity modifier.
  - *Maneuvers*: choose OPTIONS pick 2 {16 options: 16× (text)} — Learn two maneuvers of your choice from the Battle Master fighter archetype. A maneuver that calls for a save uses DC 8 + your proficiency bonus + your Strength or Dexterity modifier (your choice). _(note: Options list the 16 PHB Battle Master maneuvers. Superiority-die damage riders, reactions and save effects stay text (conditional riders and reaction triggers aren't expressible).)_
  - *Superiority Die*: uses FLAT 1/SHORT_REST — You gain one superiority die, a d6, added to any superiority dice you already have. It powers your maneuvers and is regained when you finish a short or long rest. _(note: Die size (d6) and the fact that it stacks with dice from other sources are text only.)_
  - feat note: Maneuver effects are text; save DC formula (8 + proficiency + STR or DEX) can't be expressed. The maneuver list duplicates the Battle Master options; the owner may prefer a shared source.

## Medium Armor Master
- **A:** requires PROFICIENCY MEDIUM_ARMOR · You're practised in medium armor: it no longer gives disadvantage on Dexterity (Stealth) checks, and with Dexterity 16 or higher you add up to 3 from Dexterity to your AC instead of 2.
  - *Quiet Armor*: text — Wearing medium armor doesn't impose disadvantage on your Dexterity (Stealth) checks. _(note: Removing the armor's Stealth disadvantage isn't expressible; text only.)_
  - *Improved Dexterity Cap*: text — While wearing medium armor, you can add 3, rather than 2, to your AC if your Dexterity is 16 or higher. _(note: The medium-armor Dexterity cap change is conditional on armor and Dexterity score; not expressible, text only.)_
  - feat note: Both benefits are armor-rule changes the model can't express; left as text.

## Mobile
- **A:** You move quickly: your speed rises by 10 feet, Dashing ignores difficult terrain that turn, and creatures you make a melee attack against can't make opportunity attacks against you for the rest of your turn.
  - *Speed Increase*: SPEED WALKING BONUS FLAT 10 — Your speed increases by 10 feet.
  - *Dash Through Terrain*: text — When you take the Dash action, difficult terrain costs you no extra movement for the rest of that turn. _(note: Difficult-terrain rule change is not expressible; text only.)_
  - *Hit and Run*: text — When you make a melee attack against a creature, it can't make opportunity attacks against you for the rest of your turn, whether your attack hits or not. _(note: Opportunity-attack immunity is a conditional attack rider; not expressible, text only.)_
  - feat note: Speed bonus modelled as SPEED/WALKING BONUS FLAT 10 (the PHB says 'speed'; walking is the base speed). Dash and opportunity-attack benefits are text.

## Moderately Armored
- **A:** requires PROFICIENCY LIGHT_ARMOR · You've trained with heavier protection: increase Strength or Dexterity by 1, and gain proficiency with medium armor and shields.
  - *Ability Score Increase*: choose ABILITY DEX/STR SCORE_INCREASE pick 1 — Increase your Strength or Dexterity score by 1, to a maximum of 20.
  - *Armor Training*: text — You gain proficiency with medium armor and shields. _(note: Fixed armor proficiencies (medium armor, shields) aren't expressible; text only.)_
  - feat note: Medium armor and shield proficiency left as text (S0). The ASI is declared, not applied (D19); the 20 cap is text.

## Mounted Combatant
- **A:** You fight well from the saddle: advantage on melee attacks against unmounted creatures smaller than your mount, you can take attacks aimed at your mount, and your mount avoids area damage better.
  - *Saddle Advantage*: text — While mounted, you have advantage on melee attack rolls against any unmounted creature smaller than your mount. _(note: Conditional attack advantage isn't expressible; text only.)_
  - *Shield the Mount*: text — While mounted, you can force an attack targeted at your mount to target you instead. _(note: Attack redirection isn't expressible; text only. The PHB gives it no action type, so no action is modelled.)_
  - *Mount Evasion*: text — While mounted, if your mount must make a Dexterity save for half damage, it takes no damage on a success and half damage on a failure. _(note: An evasion-style effect on the mount isn't expressible; text only.)_
  - feat note: All three benefits are conditional riders the model can't express; left as text.

## Observant
- **A:** You notice details: increase Intelligence or Wisdom by 1, read lips of creatures speaking a language you know, and gain +5 to passive Wisdom (Perception) and passive Intelligence (Investigation).
  - *Ability Score Increase*: choose ABILITY INT/WIS SCORE_INCREASE pick 1 — Increase your Intelligence or Wisdom score by 1, to a maximum of 20.
  - *Lip Reading*: text — If you can see a creature's mouth while it speaks a language you understand, you can tell what it's saying by reading its lips. _(note: Narrative ability; text only.)_
  - *Keen Senses*: text — You gain a +5 bonus to your passive Wisdom (Perception) and passive Intelligence (Investigation) scores. _(note: Passive score bonuses aren't expressible (S0/D16); a SKILL modification would wrongly raise active checks too. Text only.)_
  - feat note: Passive Perception/Investigation +5 left as text (no passive-score target). The ASI is declared, not applied (D19); the 20 cap is text.

## Polearm Master — **DISAGREE** — UNSURE
- **A:** You fight well with long hafted weapons: a glaive, halberd or quarterstaff lets you follow up with a quick jab of the butt end, and foes that step into your reach draw an opportunity attack.
  - *Butt-End Attack*: action BONUS_ACTION attack STR r10 1ROUNDS [1D4 BLUDGEONING] — When you take the Attack action and attack only with a glaive, halberd or quarterstaff, you can use a bonus action to make a melee attack with the weapon's opposite end. It deals 1d4 bludgeoning damage, and uses the same ability modifier as the weapon's normal attacks. _(note: Modelled as a bonus-action attack. The trigger (only after the Attack action, only with a glaive, halberd or quarterstaff) can't be held by the model. The ability modifier added to damage is not in the damage row (FLAT 0 base). Range 10 ft fits the glaive and halberd (reach); a quarterstaff reaches only 5 ft. Later printings also list the spear; the 2014 PHB lists the three weapons above.)_
  - *Guarded Reach*: text — While you wield a glaive, halberd, pike or quarterstaff, a creature that enters your reach provokes an opportunity attack from you with that weapon, which you make with your reaction. _(note: Reaction trigger (a creature entering your reach) can't be expressed by the model; text only.)_
  - feat note: Both benefits hinge on weapon-specific triggers the model can't hold. The butt-end strike is declared as a bonus-action attack for the sheet; the reach opportunity attack is text only.
- **B:** You fight well with long hafted weapons: the haft gives you an extra bonus-action strike, and foes stepping into your reach draw an opportunity attack.
  - *Butt-End Attack*: action BONUS_ACTION attack STR r5 1ROUNDS [1D4 BLUDGEONING] — When you take the Attack action and attack only with a glaive, halberd or quarterstaff, you can use a bonus action to strike with the weapon's opposite end. It uses the same ability modifier as the main attacks and deals 1d4 bludgeoning damage on a hit. _(note: Modelled as a bonus-action attack (1d4 bludgeoning). The trigger (must take the Attack action using only these weapons) is description only. mainAbility STR is the usual case; the book says it uses the same ability modifier as the primary attack, which the model can't reference. Range 5 is a placeholder: a glaive or halberd has 10 ft reach. The 2014 printing lists glaive, halberd and quarterstaff; later errata also added the spear.)_
  - *Reach Opportunity Attack*: text — While you wield a glaive, halberd, pike or quarterstaff, a creature that enters your reach provokes an opportunity attack from you, which you make with your reaction. _(note: Reaction trigger (opportunity attack on entering reach) can't be expressed; text only. Later errata also added the spear to this list.)_
  - feat note: Bonus attack modelled as an attack action with placeholders (ability, reach); reaction trigger left as text. Weapon list follows the 2014 printing (spear added by later errata).

## Resilient — **DISAGREE**
- **A:** Choose an ability score. It rises by 1 (to a maximum of 20), and you become proficient in saving throws that use the chosen ability.
  - *Resilient Ability*: choose ABILITY CHA/CON/DEX/INT/STR/WIS SCORE_INCREASE pick 1 — Pick one ability score. Increase it by 1, to a maximum of 20, and gain proficiency in saving throws using that ability. _(note: The +1 is declared, not applied (D19). Saving-throw proficiency in the chosen ability can't be expressed by the model (S0); it stays in the text.)_
  - feat note: Saving-throw proficiency in the chosen ability is text only (not expressible).
- **B:** Pick one ability score. It increases by 1 (to a maximum of 20), and you become proficient in saving throws that use that ability.
  - *Ability Score Increase*: choose ABILITY CHA/CON/DEX/INT/STR/WIS SCORE_INCREASE pick 1 — Increase one ability score of your choice by 1, to a maximum of 20. _(note: Declared, never applied (D19).)_
  - *Saving Throw Proficiency*: text — You gain proficiency in saving throws using the ability you chose for this feat's increase. _(note: Saving-throw proficiency can't be expressed, and it depends on the ability picked above; text only (S0/D16).)_
  - feat note: Save proficiency in the chosen ability is text only. Not marked repeatable: the 2014 PHB doesn't say it can be taken more than once.

## Ritual Caster — **DISAGREE**
- **A:** requires MIN_ABILITY 13 INT/WIS · You keep a ritual book holding two 1st-level ritual spells from one class's list, and can cast them only as rituals. You can copy further ritual spells you find into the book.
  - *Ritual Book Class*: choose OPTIONS pick 1 {6 options: (choose ABILITY CHA SPELLCASTING pick 1 + choose SPELLS lvl1 bard pick 2), (choose ABILITY CHA SPELLCASTING pick 1 + choose SPELLS lvl1 sorcerer pick 2), (choose ABILITY CHA SPELLCASTING pick 1 + choose SPELLS lvl1 warlock pick 2), (choose ABILITY INT SPELLCASTING pick 1 + choose SPELLS lvl1 wizard pick 2), (choose ABILITY WIS SPELLCASTING pick 1 + choose SPELLS lvl1 cleric pick 2), (choose ABILITY WIS SPELLCASTING pick 1 + choose SPELLS lvl1 druid pick 2)} — Choose bard, cleric, druid, sorcerer, warlock or wizard. Your ritual book starts with two 1st-level spells from that class's list that have the ritual tag, and that class's spellcasting ability is used for them.
  - *Ritual Book*: text — You can cast the spells in your book only as rituals, not with spell slots, while holding the book. When you find a ritual spell on your chosen class's list whose level is no higher than half your level (rounded up), you may copy it into the book if you spend 2 hours and 50 gp per spell level on the transcription. _(note: Ritual-only casting, the book requirement, and adding later spells (level cap, 2 hours and 50 gp per spell level) aren't expressible; text only.)_
  - feat note: The ritual-tag filter on the starting spells and the rules for copying new rituals are not held by the model.
- **B:** requires MIN_ABILITY 13 INT/WIS · You learn to cast certain spells as rituals from a ritual book. Pick a class; you start with two of its 1st-level ritual spells and can copy in more rituals you find.
  - *Ritual Class*: choose OPTIONS pick 1 {6 options: (choose ABILITY CHA SPELLCASTING pick 1 + choose SPELLS lvl1 bard pick 2), (choose ABILITY CHA SPELLCASTING pick 1 + choose SPELLS lvl1 sorcerer pick 2), (choose ABILITY CHA SPELLCASTING pick 1 + choose SPELLS lvl1 warlock pick 2), (choose ABILITY INT SPELLCASTING pick 1 + choose SPELLS lvl1 wizard pick 2), (choose ABILITY WIS SPELLCASTING pick 1 + choose SPELLS lvl1 cleric pick 2), (choose ABILITY WIS SPELLCASTING pick 1 + choose SPELLS lvl1 druid pick 2)} — Choose bard, cleric, druid, sorcerer, warlock or wizard. Your ritual book holds two 1st-level spells with the ritual tag from that class's spell list, and that class's spellcasting ability is used for these spells.
  - *Ritual Book*: text — You own a ritual book holding your chosen spells. You can cast a spell from it only as a ritual, and only while holding the book, unless you have learned that spell by some other means. _(note: Ritual-only casting and the book requirement can't be expressed; text only.)_
  - *Copying Rituals*: text — When you find a ritual spell on your chosen class's list, written down, of a level no higher than half your level (rounded up), you may copy it into the book. Each spell level costs 2 hours and 50 gp in rare inks. _(note: Adding spells over time can't be expressed; text only.)_
  - feat note: Class pick modelled per the Magic Initiate pattern. The ritual-tag filter, ritual-only casting and later copied rituals are text only.

## Savage Attacker
- **A:** Once per turn, when you roll damage for a melee weapon attack, you can reroll the weapon's damage dice and keep either result.
  - *Savage Reroll*: text — Once on each of your turns, after rolling damage dice for a melee weapon attack, you may roll the weapon's damage dice again and choose which of the two totals to use. _(note: A conditional damage reroll (once per turn) can't be expressed by the model; text only. It has no rest-based uses.)_
  - feat note: Conditional attack rider; text only.

## Sentinel
- **A:** You punish enemies near you: your opportunity attacks stop them in their tracks, Disengage doesn't protect them from you, and you can strike back when they attack someone else.
  - *Halting Strike*: text — When your opportunity attack hits a creature, its speed drops to 0 for the rest of the current turn. _(note: Conditional rider on opportunity attacks; text only.)_
  - *No Escape*: text — Creatures still provoke opportunity attacks from you when they leave your reach, even if they took the Disengage action. _(note: Change to opportunity-attack rules; text only.)_
  - *Guardian Strike*: text — When a creature within 5 feet of you makes an attack against a target other than you (and that target doesn't also have this feat), you can use your reaction to make a melee weapon attack against the attacking creature. _(note: Reaction trigger can't be expressed by the model; text only.)_
  - feat note: All three benefits are reaction triggers or opportunity-attack riders the model can't express; text only.

## Sharpshooter
- **A:** You are a deadly ranged marksman: long range doesn't hinder you, you shoot past most cover, and you can trade accuracy for heavy damage.
  - *Long Shots*: text — Attacking at long range doesn't give you disadvantage on ranged weapon attack rolls. _(note: Weapon-range rule change; text only.)_
  - *Ignore Cover*: text — Your ranged weapon attacks ignore half cover and three-quarters cover. _(note: Conditional attack rule; text only.)_
  - *Power Shot*: text — Before making a ranged attack with a weapon you're proficient with, you can take a -5 penalty to the attack roll. If the attack hits, it deals 10 extra damage. _(note: Optional -5 to hit / +10 damage is a conditional attack rider; text only.)_
  - feat note: All benefits are weapon or attack riders the model can't express; text only.

## Shield Master — **DISAGREE**
- **A:** You wield your shield offensively and defensively: shove foes with it after attacking, add its AC bonus to some Dexterity saves, and use it to avoid all damage from effects you save against.
  - *Shield Shove*: text — When you take the Attack action on your turn, you can use a bonus action to try to shove a creature within 5 feet of you with your shield. _(note: Bonus-action shove tied to taking the Attack action; not an attack roll with damage, so text only.)_
  - *Shield Cover*: text — If you aren't incapacitated, you add your shield's AC bonus to any Dexterity saving throw against a spell or other harmful effect that targets only you. _(note: Conditional saving-throw bonus (only against effects targeting only you, only while holding a shield); not expressible without approximating, text only.)_
  - *Shield Evasion*: text — If an effect lets you make a Dexterity saving throw to take only half damage, you can use your reaction to take no damage on a success, putting your shield between you and the effect. _(note: Reaction trigger; text only.)_
  - feat note: All three benefits require wielding a shield and depend on triggers or conditional save bonuses the model can't express; text only.
- **B:** You use your shield for offense and defense: shove with it after attacking, add its AC bonus to some Dexterity saves, and avoid all damage from area effects you save against.
  - *Shield Shove*: action BONUS_ACTION — If you take the Attack action on your turn, you can use a bonus action to try to shove a creature within 5 feet of you with your shield. _(note: Declared as a bonus action; the requirement to take the Attack action first is description only.)_
  - *Shield Defense*: text — While not incapacitated, you add your shield's AC bonus to Dexterity saving throws against a spell or harmful effect that targets only you. _(note: Conditional save bonus (shield's AC bonus, single-target effects only) can't be expressed; text only.)_
  - *Shield Cover*: text — When an effect lets you make a Dexterity saving throw to take only half damage, you can use your reaction to take no damage on a successful save, by putting your shield between you and the effect. _(note: Reaction trigger; text only.)_
  - feat note: Shove declared as a bonus action with its trigger in the description; the conditional save bonus and reaction are text only. All benefits require wielding a shield.

## Skilled — UNSURE
- **A:** You become proficient in three skills or tools of your choice, in any mix.
  - *Proficiencies*: choose PROFICIENCY SKILL pick 3 — Choose three proficiencies, each either a skill or a tool, in any combination. _(note: Declared as a SKILL proficiency Selection with 3 picks, but the feat also lets any of the three be a tool; the model can't express a mixed skill-or-tool pool.)_
  - feat note: A Selection has one proficiency category, so the skill-or-tool mix of the three picks isn't expressible; declared as SKILL, 3 picks.

## Skulker
- **A:** requires MIN_ABILITY 13 DEX · You excel at staying hidden: you can hide in light cover, a missed ranged shot doesn't give you away, and dim light doesn't hinder your sight-based Perception.
  - *Hide in Light Obscurement*: text — You can attempt to hide even when you are only lightly obscured from the creature you are hiding from.
  - *Silent Miss*: text — While hidden, missing a creature with a ranged weapon attack doesn't reveal where you are. _(note: Conditional attack rider; not expressible, kept as text.)_
  - *Dim Light Vision*: text — Dim light doesn't give you disadvantage on Wisdom (Perception) checks that rely on sight.
  - feat note: All three benefits are situational rules with no model target; kept as text.

## Spell Sniper — **DISAGREE**
- **A:** requires SPELLCASTING · Your attack-roll spells reach twice as far and ignore partial cover, and you learn one attack-roll cantrip from a spellcasting class list of your choice.
  - *Extended Range*: text — Any spell you cast that requires an attack roll has its range doubled. _(note: Spell range modification; not expressible, kept as text.)_
  - *Ignore Cover*: text — Your ranged spell attacks ignore half cover and three-quarters cover. _(note: Conditional attack rider; not expressible, kept as text.)_
  - *Spell List*: choose OPTIONS pick 1 {6 options: (choose ABILITY CHA SPELLCASTING pick 1 + choose SPELLS lvl0 bard pick 1), (choose ABILITY CHA SPELLCASTING pick 1 + choose SPELLS lvl0 sorcerer pick 1), (choose ABILITY CHA SPELLCASTING pick 1 + choose SPELLS lvl0 warlock pick 1), (choose ABILITY INT SPELLCASTING pick 1 + choose SPELLS lvl0 wizard pick 1), (choose ABILITY WIS SPELLCASTING pick 1 + choose SPELLS lvl0 cleric pick 1), (choose ABILITY WIS SPELLCASTING pick 1 + choose SPELLS lvl0 druid pick 1)} — Learn one cantrip that requires an attack roll from the bard, cleric, druid, sorcerer, warlock or wizard list. The chosen list sets its spellcasting ability.
  - feat note: Cantrip picks can't be filtered to spells needing an attack roll; noted on each nested cantrip Selection. Range doubling and cover-ignoring are text.
- **B:** requires SPELLCASTING · Your attack spells reach twice as far and ignore partial cover, and you learn one attack-roll cantrip from a spellcasting class list.
  - *Extended Spell Range*: text — Spells that require an attack roll have their range doubled. Your ranged spell attacks ignore half cover and three-quarters cover.
  - *Cantrip Class List*: choose OPTIONS pick 1 {6 options: (choose ABILITY CHA SPELLCASTING pick 1 + choose SPELLS lvl0 bard pick 1), (choose ABILITY CHA SPELLCASTING pick 1 + choose SPELLS lvl0 sorcerer pick 1), (choose ABILITY CHA SPELLCASTING pick 1 + choose SPELLS lvl0 warlock pick 1), (choose ABILITY INT SPELLCASTING pick 1 + choose SPELLS lvl0 wizard pick 1), (choose ABILITY WIS SPELLCASTING pick 1 + choose SPELLS lvl0 cleric pick 1), (choose ABILITY WIS SPELLCASTING pick 1 + choose SPELLS lvl0 druid pick 1)} — Learn one cantrip that requires an attack roll from the bard, cleric, druid, sorcerer, warlock, or wizard list. Your spellcasting ability for it is that class's ability.
  - feat note: Doubled range and cover-ignoring are text only (conditional attack riders). The cantrip filter 'requires an attack roll' can't be held by the SPELLS selection.

## Tavern Brawler — UNSURE
- **A:** Built for bar fights: +1 Strength or Constitution, proficiency with improvised weapons, d4 unarmed strikes, and a bonus-action grapple after a hit.
  - *Ability Score Increase*: choose ABILITY CON/STR SCORE_INCREASE pick 1 — Increase your Strength or Constitution by 1, to a maximum of 20.
  - *Improvised Weapon Proficiency*: text — You are proficient with improvised weapons. _(note: Fixed weapon proficiency; not expressible (S0), kept as text.)_
  - *Brawler's Fists*: text — Your unarmed strikes deal 1d4 damage instead of the usual amount. _(note: Changes the unarmed strike's damage die; weapon-property change not expressible, kept as text.)_
  - *Follow-Up Grapple*: text — On your turn, after you hit a creature with an unarmed strike or an improvised weapon, you can use a bonus action to try to grapple it. _(note: Bonus action triggered by a hit (conditional attack rider); not modelled as an action, kept as text.)_
  - feat note: Only the ability score increase is structured; the improvised-weapon proficiency, d4 unarmed strike and hit-triggered grapple are text.

## Tough
- **A:** Your hit point maximum grows by 2 for every character level you have, now and as you level up.
  - *Extra Hit Points*: text — When you take this feat, your hit point maximum increases by twice your character level. Each later level you gain adds another 2 to your hit point maximum. _(note: Hit-point maximum increase; not expressible (S0), kept as text.)_
  - feat note: Hit-point maximum increase isn't expressible; text only.

## War Caster
- **A:** requires SPELLCASTING · You cast well in melee: advantage to hold concentration when damaged, somatic components with full hands, and a spell in place of an opportunity attack.
  - *Steady Concentration*: text — You have advantage on Constitution saving throws you make to keep concentration on a spell after taking damage. _(note: Advantage on a Constitution save; not expressible (S0), kept as text.)_
  - *Full-Handed Casting*: text — You can perform somatic components of spells even while holding weapons or a shield in one or both hands.
  - *Reactive Spell*: text — When a hostile creature's movement provokes an opportunity attack from you, you can use your reaction to cast a spell at it instead. The spell must have a casting time of 1 action and target only that creature. _(note: Reaction trigger; not expressible, kept as text.)_
  - feat note: Concentration-save advantage and the opportunity-attack reaction aren't expressible; all benefits are text.

## Weapon Master
- **A:** Weapons training grants +1 Strength or Dexterity and proficiency with four weapons of your choice.
  - *Ability Score Increase*: choose ABILITY DEX/STR SCORE_INCREASE pick 1 — Increase your Strength or Dexterity by 1, to a maximum of 20.
  - *Weapon Proficiencies*: choose PROFICIENCY WEAPON pick 4 — Gain proficiency with four weapons of your choice, each a simple or martial weapon.
