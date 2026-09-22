package org.wolvitor.CharacterSheet.pdfimport;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.services.SpeciesCatalog;
import org.wolvitor.Classes.services.SpeciesLinker;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.SizeEnum;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

// Species D14: the PDF import wires RACE to SpeciesCatalog/SpeciesLinker.
@DataJpaTest
@Import({SpeciesImportLinker.class, SpeciesCatalog.class, SpeciesLinker.class})
class SpeciesImportLinkerTest {

    private static final long CAMPAIGN_ID = 41L;

    @Autowired private TestEntityManager entityManager;
    @Autowired private SpeciesImportLinker importLinker;

    private Character imported(String race) {
        Character character = new Character();
        character.setCampaignId(CAMPAIGN_ID);
        character.setSpecies(race);
        character.setSize(SizeEnum.SMALL);
        character.setIntelligence(10);
        character.setWisdom(12);
        character.setCharisma(15);
        return character;
    }

    private Species persist(Long campaignId, Species parent, String name, Set<Ability> abilities, Set<SizeEnum> sizes) {
        Species species = new Species(null, campaignId, parent, name);
        species.getSpellcastingAbilities().addAll(abilities);
        species.getSizes().addAll(sizes);
        entityManager.persist(species);
        if (parent != null) {
            parent.getSubspecies().add(species);
        }
        entityManager.flush();
        return species;
    }

    @Test
    void linksAMatchingLeafAndChoosesTheAbility() { // D14
        Species leaf = persist(CAMPAIGN_ID, null, "Lightfoot Halfling", Set.of(Ability.WIS, Ability.CHA), Set.of(SizeEnum.SMALL));
        Character character = imported("  lightfoot halfling ");

        importLinker.apply(character);

        assertThat(character.getLinkedSpecies()).isEqualTo(leaf);
        assertThat(character.getSpeciesSpellcastingAbility()).isEqualTo(Ability.CHA);
        assertThat(character.isManualReview()).isFalse();
    }

    @Test
    void aParentMatchFlags() { // D14 [mutate]
        Species parent = persist(CAMPAIGN_ID, null, "Lightfoot Halfling", Set.of(), Set.of());
        persist(CAMPAIGN_ID, parent, "Lightfoot Halfling (Tall)", Set.of(), Set.of());
        Character character = imported("Lightfoot Halfling");

        importLinker.apply(character);

        assertThat(character.getLinkedSpecies()).isNull();
        assertThat(character.getManualReviewReason())
                .isEqualTo("Species 'Lightfoot Halfling' is a parent species; link a subspecies");
    }

    @Test
    void noMatchFlags() { // D14 [mutate]
        persist(99L, null, "Lightfoot Halfling", Set.of(), Set.of());
        Character character = imported("Lightfoot Halfling");

        importLinker.apply(character);

        assertThat(character.getLinkedSpecies()).isNull();
        assertThat(character.getManualReviewReason()).isEqualTo("Species 'Lightfoot Halfling' not found");
    }

    @Test
    void anEmptyRaceDoesNothing() {
        Character character = imported("   ");

        importLinker.apply(character);

        assertThat(character.isManualReview()).isFalse();
    }

    @Test
    void aTieAndAWrongSizeAreFlaggedAfterLinking() {
        persist(null, null, "Lightfoot Halfling", Set.of(Ability.INT, Ability.WIS), Set.of(SizeEnum.MEDIUM));
        Character character = imported("Lightfoot Halfling");
        character.setWisdom(10);

        importLinker.apply(character);

        assertThat(character.getLinkedSpecies()).isNotNull();
        assertThat(character.getManualReviewReason()).isEqualTo(
                "Size 'SMALL' is not allowed for species 'Lightfoot Halfling'; "
                        + "Species spellcasting ability tie between INT, WIS for species 'Lightfoot Halfling'");
    }
}
