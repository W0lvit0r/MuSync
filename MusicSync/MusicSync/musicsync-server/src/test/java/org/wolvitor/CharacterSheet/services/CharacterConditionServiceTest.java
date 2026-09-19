package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.DefenseEntry;
import org.wolvitor.CharacterSheet.repos.CharacterClassEntryRepository;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.Inventory.services.CharacterInventoryService;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.dtos.CharacterSheet.CharacterConditionDTO;
import org.wolvitor.enums.ConditionImmunitySource;
import org.wolvitor.enums.ConditionSource;
import org.wolvitor.enums.Conditions;
import org.wolvitor.enums.Defendables;
import org.wolvitor.enums.DefenseTypes;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CharacterConditionServiceTest {

    private static final long CAMPAIGN_ID = 1L;
    private static final long DM_ID = 99L;
    private static final long OWNER_ID = 5L;
    private static final long OTHER_PLAYER_ID = 6L;
    private static final long CHARACTER_ID = 7L;

    @Mock
    private InventoryItemRepository inventoryItemRepository;
    @Mock
    private CatalogItemRepository catalogItemRepository;
    @Mock
    private CampaignRepository campaignRepository;
    @Mock
    private CharacterRepository characterRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CharacterClassEntryRepository characterClassEntryRepository;

    private CharacterConditionService service() {
        CharacterInventoryService inventoryService = new CharacterInventoryService(inventoryItemRepository,
                catalogItemRepository, campaignRepository, characterRepository, userRepository);
        return new CharacterConditionService(inventoryService, characterRepository, characterClassEntryRepository);
    }

    private Character givenCampaignAndCharacter() {
        User dm = new User(DM_ID, "DM", "dm@example.invalid", null, null, true, null);
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(
                new Campaign(CAMPAIGN_ID, "Test Campaign", "code", List.of(dm), dm, List.of(), null)));
        Character character = new Character();
        character.setId(CHARACTER_ID);
        character.setCampaignId(CAMPAIGN_ID);
        character.setOwnerId(OWNER_ID);
        when(characterRepository.findById(CHARACTER_ID)).thenReturn(Optional.of(character));
        return character;
    }

    @SuppressWarnings("unchecked")
    private static List<CharacterConditionDTO> body(ResponseEntity<?> response) {
        return (List<CharacterConditionDTO>) response.getBody();
    }

    private static CharacterConditionDTO row(List<CharacterConditionDTO> rows, Conditions condition) {
        return rows.stream().filter(r -> r.getCondition() == condition).findFirst().orElseThrow();
    }

    @Test
    void everyConditionExceptExhaustionGetsARow() {
        givenCampaignAndCharacter();

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(rows).hasSize(Conditions.values().length - 1);
        assertThat(rows).extracting(CharacterConditionDTO::getCondition)
                .doesNotContain(Conditions.EXHAUSTION)
                .contains(Conditions.BLINDED, Conditions.PRONE);
    }

    @Test
    void aStoredConditionIsAppliedWithManualSource() {
        Character character = givenCampaignAndCharacter();
        character.setConditions(Set.of(Conditions.PRONE));

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(row(rows, Conditions.PRONE).isApplied()).isTrue();
        assertThat(row(rows, Conditions.PRONE).getSource()).isEqualTo(ConditionSource.MANUAL);
        assertThat(row(rows, Conditions.BLINDED).isApplied()).isFalse();
        assertThat(row(rows, Conditions.BLINDED).getSource()).isNull();
    }

    @Test
    void storedExhaustionIsNotShownAndIsNotDeleted() {
        Character character = givenCampaignAndCharacter();
        character.setConditions(Set.of(Conditions.EXHAUSTION));

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(rows).extracting(CharacterConditionDTO::getCondition)
                .doesNotContain(Conditions.EXHAUSTION);
        assertThat(character.getConditions()).containsExactly(Conditions.EXHAUSTION);
    }

    @Test
    void anImmunityDefenseMarksTheRowImmuneFromDefense() {
        Character character = givenCampaignAndCharacter();
        character.getDefenses().add(new DefenseEntry(DefenseTypes.IMMUNITY, Defendables.FRIGHTENED));
        character.getDefenses().add(new DefenseEntry(DefenseTypes.RESISTANCE, Defendables.CHARMED));

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(row(rows, Conditions.FRIGHTENED).isImmune()).isTrue();
        assertThat(row(rows, Conditions.FRIGHTENED).getImmuneSource())
                .isEqualTo(ConditionImmunitySource.DEFENSE);
        assertThat(row(rows, Conditions.CHARMED).isImmune()).isFalse();
        assertThat(row(rows, Conditions.CHARMED).getImmuneSource()).isNull();
    }

    @Test
    void anImmuneConditionThatIsAlsoAppliedStaysApplied() {
        Character character = givenCampaignAndCharacter();
        character.setConditions(Set.of(Conditions.FRIGHTENED));
        character.getDefenses().add(new DefenseEntry(DefenseTypes.IMMUNITY, Defendables.FRIGHTENED));

        List<CharacterConditionDTO> rows = body(
                service().listCharacterConditions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(row(rows, Conditions.FRIGHTENED).isApplied()).isTrue();
        assertThat(row(rows, Conditions.FRIGHTENED).isImmune()).isTrue();
    }

    @Test
    void theDmCanRead() {
        givenCampaignAndCharacter();

        assertThat(service().listCharacterConditions(CAMPAIGN_ID, DM_ID, CHARACTER_ID).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void aThirdPartyIsForbidden() {
        givenCampaignAndCharacter();

        ResponseEntity<?> response = service().listCharacterConditions(CAMPAIGN_ID, OTHER_PLAYER_ID, CHARACTER_ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }
}
