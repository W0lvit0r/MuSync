package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.enums.CasterProgression;

import static org.assertj.core.api.Assertions.assertThat;

class CasterProgressionResolverTest {

    private final CasterProgressionResolver resolver = new CasterProgressionResolver();

    private static Class linkedTo(Long campaignId, String name, CasterProgression progression) {
        CharacterClass linked = new CharacterClass();
        linked.setCampaignId(campaignId);
        linked.setName(name);
        linked.setCasterProgression(progression);
        Class entry = new Class();
        entry.setLinkedClass(linked);
        return entry;
    }

    private static Subclass subclassWithProgression(CharacterClass parent, String name, CasterProgression progression) {
        Subclass subclass = new Subclass(null, parent, null, name);
        subclass.setCasterProgression(progression);
        return subclass;
    }

    @Test
    void aLinkedGlobalClassReadsItsSeededProgression() {
        assertThat(resolver.resolve(linkedTo(null, "Wizard", CasterProgression.FULL)))
                .isEqualTo(CasterProgression.FULL);
    }

    @Test
    void aLinkedHomebrewClassReadsItsOwnProgression() {
        assertThat(resolver.resolve(linkedTo(1L, "Bloodbinder", CasterProgression.HALF)))
                .isEqualTo(CasterProgression.HALF);
    }

    @Test
    void aNullProgressionOnTheLinkedClassIsANonCaster() {
        assertThat(resolver.resolve(linkedTo(1L, "Unfinished", null))).isEqualTo(CasterProgression.NONE);
    }

    @Test
    void aClassEntryWithNoLinkIsANonCaster() {
        assertThat(resolver.resolve(new Class())).isEqualTo(CasterProgression.NONE);
    }

    @Test
    void subclassProgressionOverridesClass() {
        Class entry = linkedTo(null, "Fighter", CasterProgression.NONE);
        Subclass eldritchKnight = subclassWithProgression(entry.getLinkedClass(), "Eldritch Knight", CasterProgression.THIRD);
        entry.setLinkedSubclass(eldritchKnight);

        assertThat(resolver.resolve(entry)).isEqualTo(CasterProgression.THIRD);
    }

    @Test
    void subclassWithoutProgressionFallsBackToClass() {
        Class noneEntry = linkedTo(null, "Fighter", CasterProgression.NONE);
        Subclass champion = subclassWithProgression(noneEntry.getLinkedClass(), "Champion", null);
        noneEntry.setLinkedSubclass(champion);
        assertThat(resolver.resolve(noneEntry)).isEqualTo(CasterProgression.NONE);

        Class fullEntry = linkedTo(null, "Cleric", CasterProgression.FULL);
        Subclass lifeDomain = subclassWithProgression(fullEntry.getLinkedClass(), "Life Domain", null);
        fullEntry.setLinkedSubclass(lifeDomain);
        assertThat(resolver.resolve(fullEntry)).isEqualTo(CasterProgression.FULL);
    }
}
