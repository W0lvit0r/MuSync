package org.wolvitor.Classes.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.Classes.entities.CharacterClass;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class CharacterClassRepositoryTest {

    @Autowired
    private CharacterClassRepository characterClassRepository;

    @Test
    void findsClassesForOneCampaignOnly() {
        characterClassRepository.save(new CharacterClass(null, 1L, "Barbarian", new java.util.ArrayList<>(), null));
        characterClassRepository.save(new CharacterClass(null, 2L, "Wizard", new java.util.ArrayList<>(), null));

        List<CharacterClass> found = characterClassRepository.findByCampaignId(1L);

        assertThat(found).hasSize(1);
        assertThat(found.get(0).getName()).isEqualTo("Barbarian");
    }

    @Test
    void existsByCampaignIdAndNameIgnoreCaseIsCaseInsensitive() {
        characterClassRepository.save(new CharacterClass(null, 1L, "Barbarian", new java.util.ArrayList<>(), null));

        assertThat(characterClassRepository.existsByCampaignIdAndNameIgnoreCase(1L, "barbarian")).isTrue();
        assertThat(characterClassRepository.existsByCampaignIdAndNameIgnoreCase(1L, "Wizard")).isFalse();
        assertThat(characterClassRepository.existsByCampaignIdAndNameIgnoreCase(2L, "Barbarian")).isFalse();
    }
}
