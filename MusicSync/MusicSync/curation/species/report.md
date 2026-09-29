# Species curation report: pass1 vs pass2

21 flagged of 112 features (plus species-level fields).

## Mountain Dwarf

### Ability Score Increase (`mountain-dwarf.ability-score-increase`) — non-SRD (always reviewed)
- **A:** GRANTED
  - A text: Your Constitution score increases by 2, and your Strength score increases by 2.
  - A note: Ability Score Increase is text only (spec D20). Both parts are marked author: Constitution +2 (dwarf) and Strength +2 (mountain dwarf, per 2014 PHB), paraphrased.
- **B:** GRANTED
  - B text: Your Constitution score increases by 2, and your Strength score increases by 2.
  - B note: Ability Score Increase is text only (spec D20). Both parts are authored: Constitution +2 (dwarf) and Strength +2 (mountain dwarf).

### Dwarven Armor Training (`mountain-dwarf.dwarven-armor-training`) — non-SRD (always reviewed)
- **A:** GRANTED
  - A text: You are proficient with light and medium armor.
  - A note: Armor proficiencies can't be expressed (S0/D16); text only. Non-SRD paraphrase.
- **B:** GRANTED
  - B text: You are proficient with light and medium armor.
  - B note: Fixed armor proficiencies (light, medium) can't be expressed (S0/D16); text only.

## Wood Elf

### Ability Score Increase (`wood-elf.ability-score-increase`) — non-SRD (always reviewed)
- **A:** GRANTED
  - A text: Your Dexterity score increases by 2 and your Wisdom score increases by 1.
  - A note: Ability Score Increase is text only (spec D20); no modifications. Dex +2 from the elf parent, Wis +1 from the wood elf subrace.
- **B:** GRANTED
  - B text: Your Dexterity score increases by 2, and your Wisdom score increases by 1.
  - B note: D20: Ability Score Increase is text only; no modifications.

### Elf Weapon Training (`wood-elf.elf-weapon-training`) — non-SRD (always reviewed)
- **A:** GRANTED
  - A text: You are proficient with the longsword, shortsword, shortbow, and longbow.
  - A note: Weapon proficiencies (longsword, shortsword, shortbow, longbow) can't be expressed in the model (S0/D16); text only.
- **B:** GRANTED
  - B text: You are proficient with the longsword, shortsword, shortbow, and longbow.
  - B note: Weapon proficiencies can't be expressed by the model (S0/D16); text only.

### Fleet of Foot (`wood-elf.fleet-of-foot`) — non-SRD (always reviewed)
- **A:** GRANTED · effects mod:SPEED|WALKING|SET_BASE|FLAT|35|
  - A text: Your base walking speed is 35 feet instead of 30.
- **B:** GRANTED · effects mod:SPEED|WALKING|SET_BASE|FLAT|35|
  - B text: Your base walking speed is 35 feet instead of 30.
  - B note: Wood elf has no separate Speed feature in the input; this sets the base walking speed to 35 ft.

### Mask of the Wild (`wood-elf.mask-of-the-wild`) — non-SRD (always reviewed)
- **A:** GRANTED
  - A text: You can try to hide even when you are only lightly obscured by natural phenomena, such as foliage, heavy rain, falling snow, or mist.
  - A note: Situational hiding permission; no model equivalent, text only.
- **B:** GRANTED
  - B text: You can try to hide even when you are only lightly obscured by natural phenomena such as foliage, heavy rain, falling snow, or mist.
  - B note: Hiding permission has no model target; text only.

## Drow

### Ability Score Increase (`drow.ability-score-increase`) — non-SRD (always reviewed)
- **A:** GRANTED
  - A text: Your Dexterity score increases by 2 and your Charisma score increases by 1.
  - A note: Ability Score Increase is text only (spec D20); no modifications. Dex +2 from the elf parent, Cha +1 from the drow subrace.
- **B:** GRANTED
  - B text: Your Dexterity score increases by 2, and your Charisma score increases by 1.
  - B note: D20: Ability Score Increase is text only; no modifications.

### Superior Darkvision (`drow.superior-darkvision`) — non-SRD (always reviewed)
- **A:** GRANTED · effects mod:SENSE|DARKVISION|SET_BASE|FLAT|120|
  - A text: Your darkvision reaches 120 feet: in dim light within that range you see as if in bright light, and in darkness as if in dim light, but only in shades of gray.
  - A note: Replaces the elf's 60 ft darkvision; this leaf has no separate darkvision feature.
- **B:** GRANTED · effects mod:SENSE|DARKVISION|SET_BASE|FLAT|120|
  - B text: Your darkvision reaches 120 feet instead of 60.

### Sunlight Sensitivity (`drow.sunlight-sensitivity`) — non-SRD (always reviewed)
- **A:** GRANTED
  - A text: When you, your target, or whatever you are trying to perceive is in direct sunlight, you have disadvantage on attack rolls and on Wisdom (Perception) checks that rely on sight.
  - A note: Conditional disadvantage on attacks and sight-based Perception can't be expressed in the model; text only.
- **B:** GRANTED
  - B text: While you, your target, or whatever you are trying to perceive is in direct sunlight, you have disadvantage on attack rolls and on Wisdom (Perception) checks that rely on sight.
  - B note: Situational disadvantage has no model target; text only.

### Drow Magic (`drow.drow-magic`) — non-SRD (always reviewed)
- **A:** GRANTED · effects spell:dancing lights|PERMANENT||
  - A text: You know the dancing lights cantrip. Charisma is your spellcasting ability for your Drow Magic spells.
  - A note: Charisma is the spellcasting ability (species spellcastingAbilities CHA).
- **B:** GRANTED · effects spell:dancing lights|PERMANENT||
  - B text: You know the dancing lights cantrip. Charisma is your spellcasting ability for your Drow Magic spells.

### Drow Magic: Faerie Fire (`drow.drow-magic-faerie-fire`) — non-SRD (always reviewed)
- **A:** GRANTED · effects spell:faerie fire|LIMITED|1|LONG_REST
  - A text: From 3rd level, you can cast faerie fire once with this trait and regain the ability to do so after a long rest. Charisma is your spellcasting ability.
- **B:** GRANTED · effects spell:faerie fire|LIMITED|1|LONG_REST
  - B text: From 3rd level, you can cast faerie fire once with this trait and regain the ability to do so after a long rest. Charisma is your spellcasting ability.

### Drow Magic: Darkness (`drow.drow-magic-darkness`) — non-SRD (always reviewed)
- **A:** GRANTED · effects spell:darkness|LIMITED|1|LONG_REST
  - A text: From 5th level, you can cast darkness once with this trait and regain the ability to do so after a long rest. Charisma is your spellcasting ability.
- **B:** GRANTED · effects spell:darkness|LIMITED|1|LONG_REST
  - B text: From 5th level, you can cast darkness once with this trait and regain the ability to do so after a long rest. Charisma is your spellcasting ability.

### Drow Weapon Training (`drow.drow-weapon-training`) — non-SRD (always reviewed)
- **A:** GRANTED
  - A text: You are proficient with rapiers, shortswords, and hand crossbows.
  - A note: Weapon proficiencies (rapier, shortsword, hand crossbow) can't be expressed in the model (S0/D16); text only.
- **B:** GRANTED
  - B text: You are proficient with rapiers, shortswords, and hand crossbows.
  - B note: Weapon proficiencies can't be expressed by the model (S0/D16); text only.

## Stout Halfling

### Ability Score Increase (`stout-halfling.ability-score-increase`) — non-SRD (always reviewed)
- **A:** GRANTED
  - A text: Your Dexterity score increases by 2 and your Constitution score increases by 1.
  - A note: Ability Score Increase is text only (spec D20); no modifications. Dex +2 from the halfling parent, Con +1 from the stout subrace.
- **B:** GRANTED
  - B text: Your Dexterity score increases by 2, and your Constitution score increases by 1.
  - B note: D20: Ability Score Increase is text only; no modifications.

### Stout Resilience (`stout-halfling.stout-resilience`) — non-SRD (always reviewed)
- **A:** GRANTED
  - A text: You have advantage on saving throws against poison, and you have resistance to poison damage.
  - A note: Advantage on saves against poison in general and resistance to poison damage can't be expressed in the model (S0/D16); text only. Not the POISONED condition.
- **B:** GRANTED
  - B text: You have advantage on saving throws against poison, and you have resistance to poison damage.
  - B note: S0/D16: advantage on saves against poison in general and poison damage resistance can't be expressed; text only, not approximated with POISONED / ADVANTAGE_AGAINST.

## Forest Gnome

### Ability Score Increase (`forest-gnome.ability-score-increase`) — non-SRD (always reviewed)
- **A:** GRANTED
  - A text: Your Intelligence score increases by 2 and your Dexterity score increases by 1.
  - A note: Ability Score Increase is text only (spec D20); no modifications. Int +2 from the gnome parent, Dex +1 from the forest gnome subrace.
- **B:** GRANTED
  - B text: Your Intelligence score increases by 2, and your Dexterity score increases by 1.
  - B note: D20: Ability Score Increase is text only; no modifications.

### Natural Illusionist (`forest-gnome.natural-illusionist`) — non-SRD (always reviewed)
- **A:** GRANTED · effects spell:minor illusion|PERMANENT||
  - A text: You know the minor illusion cantrip. Intelligence is your spellcasting ability for it.
  - A note: Intelligence is the spellcasting ability (species spellcastingAbilities INT).
- **B:** GRANTED · effects spell:minor illusion|PERMANENT||
  - B text: You know the minor illusion cantrip. Intelligence is your spellcasting ability for it.

### Speak with Small Beasts (`forest-gnome.speak-with-small-beasts`) — non-SRD (always reviewed)
- **A:** GRANTED
  - A text: Using sounds and gestures, you can communicate simple ideas with beasts that are Small or smaller.
  - A note: Narrative communication ability; no model equivalent, text only.
- **B:** GRANTED
  - B text: Using sounds and gestures, you can communicate simple ideas with Small or smaller beasts.
  - B note: Communication with small beasts has no model target; text only.

## Variant Human

### Ability Score Increase (`variant-human.ability-score-increase`) — marked unsure; non-SRD (always reviewed)
- **A:** CHOICE · choose ABILITY||CHA,CON,DEX,INT,STR,WIS|SCORE_INCREASE|false||1:2
  - A text: Two different ability scores of your choice each increase by 1.
  - A note: Modelled as an ABILITY selection (2 different picks, SCORE_INCREASE) with no modifications. Unsure whether D20 (ASI text only) also forbids declaring the pick as a selection; if so, make it a GRANTED text feature.
- **B:** CHOICE · choose ABILITY||CHA,CON,DEX,INT,STR,WIS|SCORE_INCREASE|false||1:2
  - B text: Two different ability scores of your choice each increase by 1.
  - B note: Declared as an ABILITY choice (SCORE_INCREASE, 2 different picks, no repeat) with no modifications, in line with D20. Unsure whether D20 (text only) also forbids declaring the choice; owner to confirm.

### Skills (`variant-human.skills`) — non-SRD (always reviewed)
- **A:** CHOICE · choose PROFICIENCY|SKILL|||false||1:1
  - A text: You gain proficiency in one skill of your choice.
- **B:** CHOICE · choose PROFICIENCY|SKILL|||false||1:1
  - B text: You gain proficiency in one skill of your choice.
  - B note: Any skill; a SKILL proficiency choice with 1 pick.

### Feat (`variant-human.feat`) — non-SRD (always reviewed)
- **A:** CHOICE · choose FEAT||||false||1:1
  - A text: You gain one feat of your choice.
- **B:** CHOICE · choose FEAT||||false||1:1
  - B text: You gain one feat of your choice.
