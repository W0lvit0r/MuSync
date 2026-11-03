# The 12 PHB backgrounds: review for approval

Status: **awaiting the owner's approval** (2026-11-03). Nothing here is seeded yet: the seed
(`musicsync-server/src/main/resources/seed/srd-backgrounds.json`) still holds Acolyte only, at version 1.

- Source of truth: `input/backgrounds.json` (entries with `"srd": false`).
- Preview of the seed the build would write: `preview/srd-backgrounds.preview.json`
  (`node build-seed.mjs --preview`; skips only the approval check, writes only the preview).
- To approve: add the source keys to `decisions.json` "approved", run `node build-seed.mjs`
  (writes the seed as version 2), then update the seed tests that pin "Acolyte only" and the four gear items.

Mechanics (skills, tools, languages, equipment, gold) are the Player's Handbook 2014's. **Every description and
feature text is our own wording**, kept short; feature names are the book's. Personality tables and variant
backgrounds are not modelled. Every feature is text only (nothing about it is mechanised).

Notation: "choice of" = one PROFICIENCY choice (pick 1) limited to the listed tools; an equipment row with
several items = the player takes one. Gold is gp. Labels are shown with the row.

---

## Charlatan
*You have made your living from lies, false names and confidence tricks, always staying one step ahead of the people you fooled.*
- **Skills:** Deception, Sleight of Hand
- **Tools:** Disguise Kit, Forgery Kit
- **Languages:** none
- **Feature – False Identity:** You keep a second, invented persona ready to use, with the papers, acquaintances and disguise to back it up. You can also produce convincing fakes of letters and official papers, provided you have seen a genuine example to copy from.
- **Equipment:** Clothes, Fine · Disguise Kit · *one of* Bottles of Colored Liquid (10) / Dice Set, Weighted / Playing Card Set, Marked / Signet Ring ("tools of the con …") · Pouch ("a belt pouch")
- **Gold:** 15

## Criminal
*You have broken the law for profit, and you still have ties to the underworld you worked in.*
- **Skills:** Deception, Stealth
- **Tools:** Thieves' Tools; choice of a gaming set: Dice Set, Playing Card Set
- **Languages:** none
- **Feature – Criminal Contact:** One trusted contact ties you into a wider web of lawbreakers. Wherever you are, you know how to get a message to that contact and receive one back, using the couriers and go-betweens of the local underworld.
- **Equipment:** Crowbar · Clothes, Common ("dark common clothes with a hood") · Pouch ("a belt pouch")
- **Gold:** 15

## Entertainer
*You live for an audience, earning your way with music, dance, acting, storytelling or another kind of show.*
- **Skills:** Acrobatics, Performance
- **Tools:** Disguise Kit; choice of a musical instrument: Bagpipes, Drum, Dulcimer, Flute, Lute, Lyre, Horn, Pan Flute, Shawm, Viol
- **Languages:** none
- **Feature – By Popular Demand:** You can always find somewhere that wants a show. As long as you perform every night, the venue houses and feeds you for free, at a modest or comfortable lifestyle depending on the place. In towns where you have played, people who recognise you are usually friendly.
- **Equipment:** *one of* the 10 instruments ("a musical instrument (one of your choice)") · Favor of an Admirer ("a love letter, lock of hair or trinket") · Clothes, Costume · Pouch
- **Gold:** 15

## Folk Hero
*You come from humble roots, but something you did made you a champion in the eyes of ordinary people, and they expect great things from you.*
- **Skills:** Animal Handling, Survival
- **Tools:** choice of artisan's tools (all 17); *vehicles (land): not modelled* (see J1)
- **Languages:** none
- **Feature – Rustic Hospitality:** Common folk treat you as one of their own. Among them you can find a place to lie low, rest or heal, and they will cover for you against the authorities or anyone else looking for you, short of putting their own lives at risk. This ends if you prove to be a threat to them.
- **Equipment:** *one of* the 17 artisan's tools · Shovel · Pot, Iron · Clothes, Common · Pouch
- **Gold:** 10

## Guild Artisan
*You learned a trade and belong to a guild of craftspeople or merchants, which gives you a place, a network and obligations.*
- **Skills:** Insight, Persuasion
- **Tools:** choice of artisan's tools (all 17)
- **Languages:** one of your choice
- **Feature – Guild Membership:** Fellow members put you up and feed you when you need it, cover your funeral, and back you if you are accused of a crime with a plausible defence. The guild can also open doors to powerful patrons and officials, sometimes for a donation. Membership costs 5 gp a month; missed dues must be paid back to stay in good standing.
- **Equipment:** *one of* the 17 artisan's tools · Letter of Introduction ("from your guild") · Clothes, Traveler's · Pouch
- **Gold:** 15

## Hermit
*You spent a long stretch of your life in isolation, in a remote place or a secluded community, and it left you with insight few others have.*
- **Skills:** Medicine, Religion
- **Tools:** Herbalism Kit
- **Languages:** one of your choice
- **Feature – Discovery:** In your seclusion you learned something nobody else knows: a deep truth about the gods or the cosmos, a place no one has found, or a lost piece of history. Decide with the DM what the secret is and what it could mean for the world.
- **Equipment:** Case, Map or Scroll ("a scroll case stuffed with notes …") · Blanket ("a winter blanket") · Clothes, Common · Herbalism Kit (no pouch)
- **Gold:** 5

## Noble
*You were born into wealth, title and influence, and you carry your family's name, privileges and expectations with you.*
- **Skills:** History, Persuasion
- **Tools:** choice of a gaming set: Dice Set, Playing Card Set
- **Languages:** one of your choice
- **Feature – Position of Privilege:** Your birth opens doors. Other aristocrats treat you as an equal, ordinary folk go out of their way to keep you happy, and few question your right to be somewhere. When you need to meet a local lord or lady, you can usually arrange it.
- **Equipment:** Clothes, Fine · Signet Ring · Scroll of Pedigree · Pouch ("a purse")
- **Gold:** 25

## Outlander
*You grew up far from towns and roads, in wild country where you learned to survive by your own skills.*
- **Skills:** Athletics, Survival
- **Tools:** choice of a musical instrument (all 10)
- **Languages:** one of your choice
- **Feature – Wanderer:** You have a sharp sense of place: you remember maps and can always picture how the surrounding land, settlements and landmarks lie. Each day you can forage enough food and fresh water for yourself and up to five companions, as long as the area has something to find.
- **Equipment:** Quarterstaff ("a staff (the Quarterstaff weapon)") · Hunting Trap · Trophy ("from an animal you killed") · Clothes, Traveler's · Pouch
- **Gold:** 10

## Sage
*You spent years studying, reading and corresponding with scholars, and your mind is full of lore from your field.*
- **Skills:** Arcana, History
- **Tools:** none
- **Languages:** two of your choice
- **Feature – Researcher:** If you can't recall a piece of lore yourself, you generally know which archive, scholar or learned creature could tell you. The DM may decide some answers are guarded, remote or lost entirely, which can make the search a quest of its own.
- **Equipment:** Ink (1 ounce bottle) ("a bottle of black ink") · Ink Pen ("a quill") · Small Knife · Letter from a Dead Colleague ("asking a question you haven't yet answered") · Clothes, Common · Pouch
- **Gold:** 10

## Sailor
*You worked aboard ships for years, weathering storms, hauling rigging and learning the ways of the sea and its crews.*
- **Skills:** Athletics, Perception
- **Tools:** Navigator's Tools; *vehicles (water): not modelled* (J1)
- **Languages:** none
- **Feature – Ship's Passage:** Old shipmates and friendly captains will carry you and your companions by sea for free, as long as everyone lends a hand with the crew's work on board. It is a favour, not a booking: the DM decides the route and how long the trip takes.
- **Equipment:** Club ("a belaying pin (the Club weapon)") · Rope, Silk (50 feet) · Lucky Charm ("e.g. a rabbit's foot or a stone with a hole in it") · Clothes, Common · Pouch
- **Gold:** 10

## Soldier
*You served in an army or a mercenary company, trained for war and followed a chain of command.*
- **Skills:** Athletics, Intimidation
- **Tools:** choice of a gaming set: Dice Set, Playing Card Set; *vehicles (land): not modelled* (J1)
- **Languages:** none
- **Feature – Military Rank:** Your old army still honours the rank you earned, and its lower-ranked soldiers take your orders. Pulling rank lets you borrow basic gear or mounts for a while and usually gets you through the gates of friendly camps and forts.
- **Equipment:** Insignia of Rank · Trophy ("taken from a fallen enemy (a dagger, broken blade or piece of a banner)") · *one of* Dice Set / Playing Card Set ("a set of bone dice or a deck of cards") · Clothes, Common · Pouch
- **Gold:** 10

## Urchin
*You grew up alone on the streets of a city, poor and overlooked, and you survived on your wits and quick hands.*
- **Skills:** Sleight of Hand, Stealth
- **Tools:** Disguise Kit, Thieves' Tools
- **Languages:** none
- **Feature – City Secrets:** Years on the streets taught you a city's shortcuts: alleys, rooftops and gaps others overlook. Outside combat, you and the companions you guide can travel between any two points in a city in half the usual time.
- **Equipment:** Small Knife · City Map ("of the city you grew up in") · Pet Mouse · Token from Parents ("to remember your parents by") · Clothes, Common · Pouch
- **Gold:** 10

---

## New gear items (14)

Seeded as global GENERAL_ITEM / GEAR / COMMON, not attunable. The PHB's equipment tables list none of them, so
**weight and value are null** for all.

| Item | Used by |
|---|---|
| Bottles of Colored Liquid (10) | Charlatan (con choice) |
| Dice Set, Weighted | Charlatan (con choice) |
| Playing Card Set, Marked | Charlatan (con choice) |
| Favor of an Admirer | Entertainer |
| Letter of Introduction | Guild Artisan |
| Scroll of Pedigree | Noble |
| Trophy | Outlander, Soldier (labels say which) |
| Small Knife | Sage, Urchin |
| Letter from a Dead Colleague | Sage |
| Lucky Charm | Sailor |
| Insignia of Rank | Soldier |
| City Map | Urchin |
| Pet Mouse | Urchin |
| Token from Parents | Urchin |

## Judgement calls (please check)

**Enum / model gaps**
- **J1 Vehicles.** `ToolProficiency` has no vehicle constants, so Folk Hero's and Soldier's *vehicles (land)* and Sailor's *vehicles (water)* are dropped (noted in each entry's curation note). Adding `VEHICLES_LAND` / `VEHICLES_WATER` would be an enum change in `musicsync-common` (plus the PDF importer's display names); not done here.
- **J2 Gaming sets.** `ToolProficiency` has only Dice Set and Playing Card Set; V9 also has Dragonchess Set and Three-Dragon Ante Set as items. Criminal's, Noble's and Soldier's gaming-set choices therefore offer two values. Adding the two constants would widen the choices.
- **J3 Seed shape.** The seed's `Selection` gained `allowedValues` (tool choices need a list). Acolyte's language choice carries `[]`; its data is otherwise byte-identical, version still 1.

**Item mappings**
- **J4** Outlander's "staff" → V8 **Quarterstaff** (weapon), not V9's arcane-focus *Staff*.
- **J5** Sailor's belaying pin → V8 **Club** (the book says it is one).
- **J6** Hermit's scroll case of notes → V9 **Case, Map or Scroll** with a label; winter blanket → V9 **Blanket** with a label (instead of new items, so they keep real weights/values). Say if you prefer dedicated items.
- **J7** Charlatan's "signet ring of an imaginary duke" → V9 **Signet Ring**; the other three con tools are new items. The ten bottles are one item "(10)" because a choice row has one quantity for all its items.
- **J8** Soldier's bone dice / deck of cards → V9 **Dice Set** / **Playing Card Set** (real gaming sets, so they match a gaming-set pick).
- **J9** Sage's quill → V9 **Ink Pen**; bottle of black ink → **Ink (1 ounce bottle)**; small knife → new **Small Knife** (the book does not call it a dagger).
- **J10** Every "belt pouch" and the Noble's "purse" → V9 **Pouch** with a label. Hermit has no pouch (the book gives only the gold).
- **J11** Criminal's dark clothes with a hood → **Clothes, Common** with a label; Entertainer's costume → **Clothes, Costume**.
- **J12** One shared **Trophy** item for Outlander (animal) and Soldier (fallen enemy); the labels tell them apart.

**PHB ambiguities**
- **J13** The Entertainer's and Outlander's instrument proficiency and the Entertainer's, Folk Hero's and Guild Artisan's equipment choice are separate choices; nothing forces the item to match the proficiency (spec "left to the builder").
- **J14** Sailor's lucky charm: the book's alternative "roll a random trinket" is not modelled.
- **J15** Guild dues (5 gp a month) and every feature effect are text only.
- **J16** No background grants a fixed language; languages are always "of your choice" with no allowed list.
