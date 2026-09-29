# Curation report: pass1-opus vs pass2-opus

2 of 315 fields flagged (batch-08).

## Faithful Hound (`srd_faithful-hound`)
- note A: The damage comes from the hound's bite, made at the start of each of your turns against one hostile creature within 5 feet of the hound; the bite uses spellcasting ability modifier + proficiency bonus as its attack bonus (attackRoll marked unsure because the text doesn't call it a 'spell attack'). Hound is invisible, can't be harmed, barks at intruders within 30 feet, sees invisible/Ethereal; spell ends if you move more than 100 feet away or dismiss it.
- note B: The damage comes from the conjured hound's bite, made at the start of each of your turns against one hostile creature within 5 feet of the hound; its attack bonus is spellcasting ability modifier + proficiency bonus (effectively a spell attack, but the text doesn't call it one, hence attackRoll unsure). Also not captured: the hound is invisible to everyone but you and can't be harmed, barks at Small or larger creatures within 30 feet that don't speak the password, sees invisible creatures and into the Ethereal Plane, ignores illusions; the spell ends early if you dismiss it or move more than 100 feet away.
- **attackRoll**: marked unsure; contradicts Open5e (false)
  - A: `true` (unsure) — "The hound's attack bonus is equal to your spellcasting ability modifier + your proficiency bonus"
  - B: `true` (unsure) — "The hound's attack bonus is equal to your spellcasting ability modifier + your proficiency bonus"
- **targetCount**: passes disagree
  - A: `1` — "bite one creature within 5 feet"
  - B: `null`

# Silent under pass1-opus+pass2-opus, but pass2-fable differs

0 field(s).
