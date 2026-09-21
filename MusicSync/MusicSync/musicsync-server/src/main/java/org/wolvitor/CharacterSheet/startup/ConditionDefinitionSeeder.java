package org.wolvitor.CharacterSheet.startup;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.entities.ConditionDefinition;
import org.wolvitor.CharacterSheet.repos.ConditionDefinitionRepository;
import org.wolvitor.enums.Conditions;

import java.util.List;

// Real application data the Conditions view needs to say anything useful --
// runs unconditionally at boot, same as SkillDefinitionSeeder. Idempotent:
// only inserts when the table is empty. (Unlike GlobalClassSeeder, which
// upserts by source key on every boot, this seeder has no per-row identity
// to upsert against, so empty-table-only is its idempotency check.)
//
// LICENCE NOTE: the descriptions below are original summaries of each
// condition's mechanical effects, written for this project in our own
// words. No Player's Handbook or SRD text is reproduced or quoted, so no
// attribution is required or included. If this project later chooses to
// ship SRD 5.1 wording instead, that is a data-only change to this seeder
// -- but it must restore a CC-BY-4.0 attribution notice (surfaced somewhere
// the user can see it, e.g. an About/Credits screen) at the same time.
@Component
@RequiredArgsConstructor
@Slf4j
public class ConditionDefinitionSeeder {

    private final ConditionDefinitionRepository conditionDefinitionRepository;

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        if (conditionDefinitionRepository.count() > 0) {
            return;
        }
        conditionDefinitionRepository.saveAll(defaults());
        log.info("Seeded {} condition definitions.", Conditions.values().length);
    }

    private static List<ConditionDefinition> defaults() {
        return List.of(
                definition(Conditions.BLINDED, "Blinded",
                        "A blinded creature can't see anything and automatically fails any check that depends on "
                                + "sight. Attackers get advantage on attacks against it, while its own attacks are "
                                + "made at disadvantage."),
                definition(Conditions.CHARMED, "Charmed",
                        "A charmed creature can't attack whoever charmed it or target them with harmful abilities, "
                                + "and that charmer has advantage on social checks made to influence it."),
                definition(Conditions.DEAFENED, "Deafened",
                        "A deafened creature can't hear at all and automatically fails any check that relies on "
                                + "hearing."),
                definition(Conditions.EXHAUSTION, "Exhaustion",
                        "Exhaustion builds up in levels rather than being all-or-nothing: each additional level "
                                + "piles on a worse penalty, starting with disadvantage on ability checks and "
                                + "progressing through halved speed, disadvantage on attack rolls and saving throws, "
                                + "a halved hit point maximum, and a speed of zero, until the highest level is "
                                + "fatal. Levels typically clear one at a time with a long rest."),
                definition(Conditions.FRIGHTENED, "Frightened",
                        "A frightened creature has disadvantage on ability checks and attack rolls while it can "
                                + "see whatever is frightening it, and it can't willingly move closer to that "
                                + "source."),
                definition(Conditions.GRAPPLED, "Grappled",
                        "A grappled creature's speed becomes zero and it can't benefit from any bonus to speed, "
                                + "though it can still act and attack normally; the condition ends if the grappler "
                                + "is incapacitated or if some other effect moves the creature out of the "
                                + "grappler's reach."),
                definition(Conditions.INCAPACITATED, "Incapacitated",
                        "An incapacitated creature can't take actions or reactions, though it can still be moved "
                                + "and can still be the target of other creatures' actions."),
                definition(Conditions.INVISIBLE, "Invisible",
                        "An invisible creature can't be seen without special senses that pierce invisibility, "
                                + "which gives it advantage on attacks against creatures that can't see it while "
                                + "those creatures attack it at disadvantage; it can still be found by sound, "
                                + "scent, or tracks."),
                definition(Conditions.PARALYZED, "Paralyzed",
                        "A paralyzed creature can't move, speak, or take actions or reactions, and it "
                                + "automatically fails Strength and Dexterity saving throws. Attack rolls against "
                                + "it have advantage, and any hit becomes a critical hit if the attacker is within "
                                + "5 feet of it."),
                definition(Conditions.PETRIFIED, "Petrified",
                        "A petrified creature is transformed into solid stone along with anything it's wearing or "
                                + "carrying, becomes unaware of its surroundings, can't move or speak, and stops "
                                + "aging; it has resistance to all damage and is immune to poison and disease "
                                + "while in this state."),
                definition(Conditions.POISONED, "Poisoned",
                        "A poisoned creature has disadvantage on attack rolls and ability checks until the "
                                + "poisoning is cured or otherwise ends."),
                definition(Conditions.PRONE, "Prone",
                        "A prone creature is lying on the ground and can only crawl or spend movement to stand "
                                + "back up; its own attack rolls are made at disadvantage, and attack rolls "
                                + "against it have advantage if the attacker is within 5 feet of it and "
                                + "disadvantage otherwise."),
                definition(Conditions.RESTRAINED, "Restrained",
                        "A restrained creature's speed becomes zero, attack rolls against it have advantage, and "
                                + "its own attack rolls and Dexterity saving throws are made at disadvantage."),
                definition(Conditions.STUNNED, "Stunned",
                        "A stunned creature can't move or take actions or reactions, can speak only falteringly, "
                                + "automatically fails Strength and Dexterity saves, and attackers get advantage "
                                + "against it."),
                definition(Conditions.UNCONSCIOUS, "Unconscious",
                        "An unconscious creature is incapacitated, can't move or speak, is unaware of its "
                                + "surroundings, drops whatever it's holding and falls prone, and automatically "
                                + "fails Strength and Dexterity saving throws. Attack rolls against it have "
                                + "advantage, and any hit becomes a critical hit if the attacker is within 5 feet "
                                + "of it."));
    }

    private static ConditionDefinition definition(Conditions condition, String label, String description) {
        return new ConditionDefinition(null, condition, label, description);
    }
}
