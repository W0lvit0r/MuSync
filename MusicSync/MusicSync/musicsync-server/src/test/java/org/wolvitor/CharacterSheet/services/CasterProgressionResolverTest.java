package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Classes.entities.CharacterClass;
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
}
