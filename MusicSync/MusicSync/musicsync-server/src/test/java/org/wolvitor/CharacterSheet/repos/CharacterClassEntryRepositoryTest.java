package org.wolvitor.CharacterSheet.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.repos.CharacterClassRepository;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Proves findByCampaignClassIsNullAndNameIgnoreCaseAndCharacter_CampaignId
// against a real database. This is the layer a Mockito-based
// ClassManagementServiceTest can never exercise: a mock returns whatever
// it's told to regardless of what the derived query method actually says,
// so a broken campaign filter or a broken case-insensitive match would be
// invisible to the mocked tests alone. Mirrors the style of
// CharacterClassRepositoryTest (Classes.repos), which proves the same kind
// of per-campaign guarantee for the sibling repository.
@DataJpaTest
class CharacterClassEntryRepositoryTest {

    @Autowired
    private CharacterClassEntryRepository characterClassEntryRepository;

    @Autowired
    private CharacterRepository characterRepository;

    @Autowired
    private CharacterClassRepository characterClassRepository;

    private Character characterInCampaign(long campaignId) {
        Character character = new Character();
        character.setCampaignId(campaignId);
        character.setOwnerId(5L);
        character.setName("Test Character");
        return character;
    }

    @Test
    void findsAnUnlinkedEntryMatchingNameInThatCampaign() {
        Character character = characterInCampaign(1L);
        Class entry = new Class();
        entry.setCharacter(character);
        entry.setName("Barbarian");
        character.getClasses().add(entry);
        characterRepository.save(character);
        characterRepository.flush();

        List<Class> found = characterClassEntryRepository
                .findByCampaignClassIsNullAndNameIgnoreCaseAndCharacter_CampaignId("Barbarian", 1L);

        assertThat(found).hasSize(1);
        assertThat(found.get(0).getName()).isEqualTo("Barbarian");
    }

    @Test
    void doesNotReturnAMatchingEntryFromAnotherCampaign() {
        Character characterInCampaignOne = characterInCampaign(1L);
        Class entryInCampaignOne = new Class();
        entryInCampaignOne.setCharacter(characterInCampaignOne);
        entryInCampaignOne.setName("Barbarian");
        characterInCampaignOne.getClasses().add(entryInCampaignOne);
        characterRepository.save(characterInCampaignOne);

        Character characterInCampaignTwo = characterInCampaign(2L);
        Class entryInCampaignTwo = new Class();
        entryInCampaignTwo.setCharacter(characterInCampaignTwo);
        entryInCampaignTwo.setName("Barbarian");
        characterInCampaignTwo.getClasses().add(entryInCampaignTwo);
        characterRepository.save(characterInCampaignTwo);
        characterRepository.flush();

        List<Class> found = characterClassEntryRepository
                .findByCampaignClassIsNullAndNameIgnoreCaseAndCharacter_CampaignId("Barbarian", 1L);

        assertThat(found).hasSize(1);
        assertThat(found.get(0).getCharacter().getCampaignId()).isEqualTo(1L);
    }

    @Test
    void matchesTheNameCaseInsensitivelyAtTheQueryLevel() {
        Character character = characterInCampaign(1L);
        Class entry = new Class();
        entry.setCharacter(character);
        entry.setName("barbarian");
        character.getClasses().add(entry);
        characterRepository.save(character);
        characterRepository.flush();

        List<Class> found = characterClassEntryRepository
                .findByCampaignClassIsNullAndNameIgnoreCaseAndCharacter_CampaignId("Barbarian", 1L);

        assertThat(found).hasSize(1);
    }

    @Test
    void excludesAnEntryThatAlreadyHasACampaignClassLinked() {
        CharacterClass campaignClass = characterClassRepository.save(
                new CharacterClass(null, 1L, "Barbarian", new ArrayList<>(), null));

        Character character = characterInCampaign(1L);
        Class linkedEntry = new Class();
        linkedEntry.setCharacter(character);
        linkedEntry.setName("Barbarian");
        linkedEntry.setCampaignClass(campaignClass);
        character.getClasses().add(linkedEntry);
        characterRepository.save(character);
        characterRepository.flush();

        List<Class> found = characterClassEntryRepository
                .findByCampaignClassIsNullAndNameIgnoreCaseAndCharacter_CampaignId("Barbarian", 1L);

        assertThat(found).isEmpty();
    }
}
