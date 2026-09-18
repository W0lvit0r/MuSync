package org.wolvitor.Inventory.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Inventory.entities.InventoryItem;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.common.repos.UserRepository;
import org.wolvitor.dtos.Inventory.CharacterActionDTO;
import org.wolvitor.enums.ActionSourceType;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CharacterActionServiceTest {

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

    private CharacterActionService service() {
        CharacterInventoryService inventoryService = new CharacterInventoryService(inventoryItemRepository,
                catalogItemRepository, campaignRepository, characterRepository, userRepository);
        return new CharacterActionService(inventoryService, inventoryItemRepository);
    }

    private void givenCampaignAndCharacter() {
        User dm = new User(DM_ID, "DM", "dm@example.invalid", null, null, true, null);
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(
                new Campaign(CAMPAIGN_ID, "Test Campaign", "code", List.of(dm), dm, List.of(), null)));
        Character character = new Character();
        character.setId(CHARACTER_ID);
        character.setCampaignId(CAMPAIGN_ID);
        character.setOwnerId(OWNER_ID);
        when(characterRepository.findById(CHARACTER_ID)).thenReturn(Optional.of(character));
    }

    private static Action action(long id, CatalogItem item, String description, boolean weaponAttack, boolean requiresAttunement) {
        Action action = new Action(id, null, ActionType.ACTION, weaponAttack, description, null, null, null, null, null,
                new ArrayList<>());
        action.setCatalogItem(item);
        action.setWeaponAttack(weaponAttack);
        action.setRequiresAttunement(requiresAttunement);
        item.getActions().add(action);
        return action;
    }

    private static CatalogItem dagger() {
        CatalogItem dagger = new CatalogItem();
        dagger.setId(20L);
        dagger.setName("Dagger");
        dagger.setCategory(ItemCategory.WEAPON);
        dagger.setRarity(Rarity.COMMON);
        action(200L, dagger, "Dagger", true, false);
        return dagger;
    }

    private static CatalogItem flameTongue() {
        CatalogItem sword = new CatalogItem();
        sword.setId(21L);
        sword.setName("Flame Tongue");
        sword.setCategory(ItemCategory.WEAPON);
        sword.setRarity(Rarity.RARE);
        sword.setAttunable(true);
        action(212L, sword, "Ignite", false, true);
        action(211L, sword, "Parry", false, false);
        action(210L, sword, "Flame Tongue", true, false);
        return sword;
    }

    private static InventoryItem entry(long id, CatalogItem item, int quantity, boolean attuned) {
        InventoryItem entry = new InventoryItem(id, CAMPAIGN_ID, OWNER_ID, item, quantity);
        entry.setCharacterId(CHARACTER_ID);
        entry.setStackable(!item.isAttunable());
        entry.setAttuned(attuned);
        return entry;
    }

    @SuppressWarnings("unchecked")
    private static List<CharacterActionDTO> body(ResponseEntity<?> response) {
        return (List<CharacterActionDTO>) response.getBody();
    }

    @Test
    void oneSetOfActionsPerEntryWithTheWeaponAttackFirst() {
        givenCampaignAndCharacter();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of(
                entry(30L, dagger(), 5, false),
                entry(31L, flameTongue(), 1, true)));

        List<CharacterActionDTO> actions = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(actions).extracting(dto -> dto.getAction().getDescription())
                .containsExactly("Dagger", "Flame Tongue", "Parry", "Ignite");
        assertThat(actions.get(0).getSourceType()).isEqualTo(ActionSourceType.ITEM);
        assertThat(actions.get(0).getInventoryEntryId()).isEqualTo(30L);
        assertThat(actions.get(0).getCatalogItemId()).isEqualTo(20L);
        assertThat(actions.get(0).getItemName()).isEqualTo("Dagger");
        assertThat(actions.get(0).getAction().isWeaponAttack()).isTrue();
        assertThat(actions.get(3).getAction().isRequiresAttunement()).isTrue();
    }

    @Test
    void attunementOnlyActionsNeedAnAttunedEntry() {
        givenCampaignAndCharacter();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of(
                entry(31L, flameTongue(), 1, false)));

        List<CharacterActionDTO> actions = body(service().listCharacterActions(CAMPAIGN_ID, DM_ID, CHARACTER_ID));

        assertThat(actions).extracting(dto -> dto.getAction().getDescription())
                .containsExactly("Flame Tongue", "Parry");
    }

    @Test
    void twoCopiesOfAWeaponGiveTwoAttacks() {
        givenCampaignAndCharacter();
        CatalogItem sword = flameTongue();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of(
                entry(31L, sword, 1, false), entry(32L, sword, 1, false)));

        List<CharacterActionDTO> actions = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        assertThat(actions).filteredOn(dto -> dto.getAction().isWeaponAttack())
                .extracting(CharacterActionDTO::getInventoryEntryId).containsExactly(31L, 32L);
    }

    @Test
    void strangersAreRejectedAndUnknownCharactersAre404() {
        givenCampaignAndCharacter();
        ResponseEntity<?> other = service().listCharacterActions(CAMPAIGN_ID, OTHER_PLAYER_ID, CHARACTER_ID);
        assertThat(other.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(other.getBody()).isEqualTo(Map.of("message",
                "only the character's owner or the campaign's DM can view this character's actions"));

        when(characterRepository.findById(404L)).thenReturn(Optional.empty());
        assertThat(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, 404L).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void anEmptyInventoryHasNoActions() {
        givenCampaignAndCharacter();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of(
                entry(33L, new CatalogItem(22L, "Torch", null, ItemType.GEAR, Rarity.COMMON, 1.0), 3, false)));

        assertThat(body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID))).isEmpty();
    }

    @Test
    void anItemRowCarriesTheItemFieldsAndNoFeatureFields() {
        givenCampaignAndCharacter();
        when(inventoryItemRepository.findByCharacterIdOrderByIdAsc(CHARACTER_ID)).thenReturn(List.of(
                entry(30L, dagger(), 5, false)));

        List<CharacterActionDTO> actions = body(service().listCharacterActions(CAMPAIGN_ID, OWNER_ID, CHARACTER_ID));

        CharacterActionDTO row = actions.get(0);
        assertThat(row.getSourceType()).isEqualTo(ActionSourceType.ITEM);
        assertThat(row.getInventoryEntryId()).isNotNull();
        assertThat(row.getFeatureId()).isNull();
        assertThat(row.getFeatureName()).isNull();
        assertThat(row.getFeatureMaxUses()).isNull();
        assertThat(row.getFeatureRegainAt()).isNull();
    }
}
