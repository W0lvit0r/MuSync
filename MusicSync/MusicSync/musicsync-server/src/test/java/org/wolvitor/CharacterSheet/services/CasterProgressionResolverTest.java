package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.ClassDefinition;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.enums.CasterProgression;

import static org.assertj.core.api.Assertions.assertThat;

class CasterProgressionResolverTest {

    private final CasterProgressionResolver resolver = new CasterProgressionResolver();

    @Test
    void aMatchedSrdClassReadsItsSeededProgression() {
        ClassDefinition wizard = new ClassDefinition();
        wizard.setName("Wizard");
        wizard.setCasterProgression(CasterProgression.FULL);
        Class entry = new Class();
        entry.setClassDefinition(wizard);

        assertThat(resolver.resolve(entry)).isEqualTo(CasterProgression.FULL);
    }

    // Most characters' real class is the DM's homebrew campaign class,
    // which the PDF import could not match to an SRD definition.
    @Test
    void anUnmatchedHomebrewClassReadsTheCampaignClassesProgression() {
        CharacterClass homebrew = new CharacterClass();
        homebrew.setName("Bloodbinder");
        homebrew.setCasterProgression(CasterProgression.HALF);
        Class entry = new Class();
        entry.setCampaignClass(homebrew);

        assertThat(resolver.resolve(entry)).isEqualTo(CasterProgression.HALF);
    }

    // The SRD definition wins when both are present: it is seeded data we
    // control, the campaign class is whatever a DM typed.
    @Test
    void theSrdDefinitionTakesPrecedenceOverTheCampaignClass() {
        ClassDefinition cleric = new ClassDefinition();
        cleric.setCasterProgression(CasterProgression.FULL);
        CharacterClass homebrew = new CharacterClass();
        homebrew.setCasterProgression(CasterProgression.NONE);
        Class entry = new Class();
        entry.setClassDefinition(cleric);
        entry.setCampaignClass(homebrew);

        assertThat(resolver.resolve(entry)).isEqualTo(CasterProgression.FULL);
    }

    @Test
    void aClassEntryWithNeitherLinkIsANonCaster() {
        assertThat(resolver.resolve(new Class())).isEqualTo(CasterProgression.NONE);
    }

    @Test
    void aNullProgressionOnALinkedClassIsTreatedAsNonCaster() {
        ClassDefinition unseeded = new ClassDefinition();
        unseeded.setCasterProgression(null);
        Class entry = new Class();
        entry.setClassDefinition(unseeded);

        assertThat(resolver.resolve(entry)).isEqualTo(CasterProgression.NONE);
    }
}
