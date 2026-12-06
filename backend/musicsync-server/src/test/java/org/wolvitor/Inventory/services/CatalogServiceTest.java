package org.wolvitor.Inventory.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.repos.BackgroundRepository;
import org.wolvitor.Inventory.entities.BaseArmor;
import org.wolvitor.Inventory.entities.BaseWeapon;
import org.wolvitor.Inventory.repos.BaseArmorRepository;
import org.wolvitor.Inventory.repos.BaseWeaponRepository;
import org.wolvitor.Inventory.repos.InventoryItemRepository;
import org.wolvitor.PotionCraft.repos.PlayerIngredientHoldingRepository;
import org.wolvitor.PotionCraft.repos.RecipeIngredientRepository;
import org.wolvitor.PotionCraft.repos.RecipeRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.dtos.Inventory.ArmorStatsRequestDTO;
import org.wolvitor.dtos.Inventory.CatalogItemRequestDTO;
import org.wolvitor.dtos.Inventory.WeaponStatsRequestDTO;
import org.wolvitor.dtos.common.CatalogItemDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.ArmorClassification;
import org.wolvitor.enums.ArmorType;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;
import org.wolvitor.enums.WeaponProperty;
import org.wolvitor.enums.WeaponType;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CatalogServiceTest {

    private static final long CAMPAIGN_ID = 1L;
    private static final long DM_ID = 99L;
    private static final long CO_OWNER_ID = 5L;
    private static final long OUTSIDER_ID = 42L;

    @Mock
    private CatalogItemRepository catalogItemRepository;
    @Mock
    private CampaignRepository campaignRepository;
    @Mock
    private BaseArmorRepository baseArmorRepository;
    @Mock
    private BaseWeaponRepository baseWeaponRepository;
    @Mock
    private InventoryItemRepository inventoryItemRepository;
    @Mock
    private PlayerIngredientHoldingRepository playerIngredientHoldingRepository;
    @Mock
    private RecipeRepository recipeRepository;
    @Mock
    private RecipeIngredientRepository recipeIngredientRepository;
    @Mock
    private BackgroundRepository backgroundRepository;
    @Spy
    private WeaponAttackActionSync weaponAttackActionSync = new WeaponAttackActionSync();

    @InjectMocks
    private CatalogService catalogService;

    // The co-owner is a member but not the DM: only the owner may write.
    private void givenCampaign() {
        User dm = new User(DM_ID, "DM", "dm@example.invalid", null, null, true, null, null);
        User coOwner = new User(CO_OWNER_ID, "Co", "co@example.invalid", null, null, true, null, null);
        when(campaignRepository.findById(CAMPAIGN_ID)).thenReturn(Optional.of(
                new Campaign(CAMPAIGN_ID, "Test Campaign", "code", List.of(dm, coOwner), dm, List.of(coOwner), null)));
    }

    private void givenSaveReturnsItsArgument() {
        when(catalogItemRepository.save(any(CatalogItem.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private static BaseArmor hide() {
        return new BaseArmor(3L, ArmorType.HIDE, ArmorClassification.MEDIUM, 12, Ability.DEX, 2, 0, null, false,
                12.0, new BigDecimal("10.00"));
    }

    private static BaseArmor breastplate() {
        return new BaseArmor(7L, ArmorType.BREASTPLATE, ArmorClassification.MEDIUM, 14, Ability.DEX, 2, 0, null,
                false, 20.0, new BigDecimal("400.00"));
    }

    private static BaseWeapon longbow() {
        return new BaseWeapon(36L, WeaponType.LONGBOW, true, true, DamageDie.D8, 1, null, DamageTypes.PIERCING,
                Set.of(WeaponProperty.AMMUNITION, WeaponProperty.HEAVY, WeaponProperty.TWO_HANDED), 150, 600, null,
                null, 2.0, new BigDecimal("50.00"));
    }

    private static CatalogItem campaignPotion() {
        CatalogItem item = new CatalogItem(10L, "Potion", "Heals.", ItemType.MAGIC_ITEMS, Rarity.COMMON, 0.5);
        item.setCampaignId(CAMPAIGN_ID);
        return item;
    }

    private static CatalogItem campaignArmor() {
        CatalogItem item = new CatalogItem();
        item.setId(11L);
        item.setName("Hide of the Bear");
        item.setCategory(ItemCategory.ARMOR);
        item.setRarity(Rarity.RARE);
        item.setCampaignId(CAMPAIGN_ID);
        item.setArmorStats(CatalogItemMerger.armorStatsFrom(hide()));
        item.getArmorStats().setBaseAc(13);
        return item;
    }

    private static CatalogItemRequestDTO generalRequest() {
        CatalogItemRequestDTO request = new CatalogItemRequestDTO();
        request.setName("Rope");
        request.setCategory(ItemCategory.GENERAL_ITEM);
        request.setItemType(ItemType.GEAR);
        request.setRarity(Rarity.COMMON);
        request.setWeight(Optional.of(10.0));
        return request;
    }

    private static CatalogItemRequestDTO armorRequest(Long baseArmorId) {
        ArmorStatsRequestDTO armor = new ArmorStatsRequestDTO();
        armor.setBaseArmorId(baseArmorId);
        CatalogItemRequestDTO request = new CatalogItemRequestDTO();
        request.setName("Hide of the Bear");
        request.setCategory(ItemCategory.ARMOR);
        request.setRarity(Rarity.RARE);
        request.setArmor(armor);
        return request;
    }

    // --- list ---

    @Test
    void listCatalogMapsRepositoryResultsToDto() {
        when(catalogItemRepository.findVisibleToCampaign(eq(CAMPAIGN_ID), isNull(), isNull()))
                .thenReturn(List.of(campaignPotion()));

        List<CatalogItemDTO> result = catalogService.listCatalog(CAMPAIGN_ID, null, null);

        assertThat(result).singleElement().satisfies(dto -> assertThat(dto.getName()).isEqualTo("Potion"));
    }

    @Test
    void listCatalogPassesTheFilters() {
        when(catalogItemRepository.findVisibleToCampaign(CAMPAIGN_ID, ItemCategory.GENERAL_ITEM, ItemType.GEAR))
                .thenReturn(List.of());

        assertThat(catalogService.listCatalog(CAMPAIGN_ID, ItemCategory.GENERAL_ITEM, ItemType.GEAR)).isEmpty();
    }

    // --- get ---

    @Test
    void memberGetsACampaignOrGlobalItem() {
        givenCampaign();
        CatalogItem global = new CatalogItem(12L, "Torch", null, ItemType.GEAR, Rarity.COMMON, 1.0);
        when(catalogItemRepository.findById(12L)).thenReturn(Optional.of(global));

        ResponseEntity<?> response = catalogService.getCatalogItem(CAMPAIGN_ID, CO_OWNER_ID, 12L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((CatalogItemDTO) response.getBody()).getName()).isEqualTo("Torch");
    }

    @Test
    void getRejectsUnknownCampaignNonMembersAndOtherCampaignsItems() {
        when(campaignRepository.findById(2L)).thenReturn(Optional.empty());
        assertThat(catalogService.getCatalogItem(2L, DM_ID, 10L).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        givenCampaign();
        ResponseEntity<?> outsider = catalogService.getCatalogItem(CAMPAIGN_ID, OUTSIDER_ID, 10L);
        assertThat(outsider.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(outsider.getBody()).isEqualTo(Map.of("message", "only members of this campaign can view its items"));

        CatalogItem foreign = campaignPotion();
        foreign.setCampaignId(2L);
        when(catalogItemRepository.findById(10L)).thenReturn(Optional.of(foreign));
        assertThat(catalogService.getCatalogItem(CAMPAIGN_ID, DM_ID, 10L).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    // --- create ---

    @Test
    void dmCreatesAGeneralItem() {
        givenCampaign();
        givenSaveReturnsItsArgument();
        CatalogItemRequestDTO request = generalRequest();
        request.setValue(Optional.of(new BigDecimal("1.00")));
        request.setAttunable(false);

        ResponseEntity<?> response = catalogService.createCatalogItem(CAMPAIGN_ID, DM_ID, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        CatalogItemDTO body = (CatalogItemDTO) response.getBody();
        assertThat(body.getCategory()).isEqualTo(ItemCategory.GENERAL_ITEM);
        assertThat(body.getItemType()).isEqualTo(ItemType.GEAR);
        assertThat(body.getCampaignId()).isEqualTo(CAMPAIGN_ID);
        assertThat(body.getWeight()).isEqualTo(10.0);
        assertThat(body.getValue()).isEqualByComparingTo("1.00");
    }

    @Test
    void createRejectsUnknownCampaignAndNonDms() {
        when(campaignRepository.findById(2L)).thenReturn(Optional.empty());
        assertThat(catalogService.createCatalogItem(2L, DM_ID, generalRequest()).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        givenCampaign();
        ResponseEntity<?> coOwner = catalogService.createCatalogItem(CAMPAIGN_ID, CO_OWNER_ID, generalRequest());
        assertThat(coOwner.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(coOwner.getBody()).isEqualTo(Map.of("message", "only the campaign's DM can manage catalog items"));
        verify(catalogItemRepository, never()).save(any());
    }

    @Test
    void createRejectsInvalidRequestsWithoutSaving() {
        givenCampaign();
        CatalogItemRequestDTO noCategory = generalRequest();
        noCategory.setCategory(null);
        CatalogItemRequestDTO generalWithArmor = generalRequest();
        generalWithArmor.setArmor(new ArmorStatsRequestDTO());
        CatalogItemRequestDTO noRarity = generalRequest();
        noRarity.setRarity(null);

        assertThat(catalogService.createCatalogItem(CAMPAIGN_ID, DM_ID, noCategory).getBody())
                .isEqualTo(Map.of("message", "category is required"));
        assertThat(catalogService.createCatalogItem(CAMPAIGN_ID, DM_ID, generalWithArmor).getBody())
                .isEqualTo(Map.of("message", "armor fields are only allowed for ARMOR items"));
        ResponseEntity<?> response = catalogService.createCatalogItem(CAMPAIGN_ID, DM_ID, noRarity);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "rarity is required"));
        verify(catalogItemRepository, never()).save(any());
    }

    @Test
    void armorCreatedFromABaseCopiesItsValuesAndSentValuesWin() {
        givenCampaign();
        givenSaveReturnsItsArgument();
        when(baseArmorRepository.findById(3L)).thenReturn(Optional.of(hide()));
        CatalogItemRequestDTO request = armorRequest(3L);
        request.getArmor().setBaseAC(13);
        request.getArmor().setMaxAbilityBonus(Optional.empty());
        request.setWeight(Optional.empty());

        ResponseEntity<?> response = catalogService.createCatalogItem(CAMPAIGN_ID, DM_ID, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        CatalogItemDTO body = (CatalogItemDTO) response.getBody();
        assertThat(body.getCategory()).isEqualTo(ItemCategory.ARMOR);
        assertThat(body.getItemType()).isNull();
        assertThat(body.getArmor().getBaseArmorId()).isEqualTo(3L);
        assertThat(body.getArmor().getBaseAC()).isEqualTo(13);
        assertThat(body.getArmor().getAbility()).isEqualTo(Ability.DEX);
        assertThat(body.getArmor().getMaxAbilityBonus()).isNull();
        assertThat(body.getValue()).isEqualByComparingTo("10.00");
        assertThat(body.getWeight()).isNull();
    }

    @Test
    void armorNeedsAnExistingBase() {
        givenCampaign();
        when(baseArmorRepository.findById(404L)).thenReturn(Optional.empty());

        CatalogItemRequestDTO withoutArmorPart = armorRequest(null);
        withoutArmorPart.setArmor(null);
        assertThat(catalogService.createCatalogItem(CAMPAIGN_ID, DM_ID, withoutArmorPart).getBody())
                .isEqualTo(Map.of("message", "baseArmorId is required for ARMOR items"));
        assertThat(catalogService.createCatalogItem(CAMPAIGN_ID, DM_ID, armorRequest(null)).getBody())
                .isEqualTo(Map.of("message", "baseArmorId is required for ARMOR items"));
        assertThat(catalogService.createCatalogItem(CAMPAIGN_ID, DM_ID, armorRequest(404L)).getBody())
                .isEqualTo(Map.of("message", "baseArmorId does not exist"));
        verify(catalogItemRepository, never()).save(any());
    }

    @Test
    void weaponCreatedFromABaseGetsItsDefaults() {
        givenCampaign();
        givenSaveReturnsItsArgument();
        when(baseWeaponRepository.findById(36L)).thenReturn(Optional.of(longbow()));
        WeaponStatsRequestDTO weapon = new WeaponStatsRequestDTO();
        weapon.setBaseWeaponId(36L);
        CatalogItemRequestDTO request = new CatalogItemRequestDTO();
        request.setName("Longbow of Dawn");
        request.setCategory(ItemCategory.WEAPON);
        request.setRarity(Rarity.RARE);
        request.setAttunable(true);
        request.setWeapon(weapon);

        ResponseEntity<?> response = catalogService.createCatalogItem(CAMPAIGN_ID, DM_ID, request);

        CatalogItemDTO body = (CatalogItemDTO) response.getBody();
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(body.isAttunable()).isTrue();
        assertThat(body.getWeapon().getAttackAbility()).isEqualTo(Ability.DEX);
        assertThat(body.getWeapon().getAttackModifier()).isZero();
        assertThat(body.getWeapon().getNormalRange()).isEqualTo(150);
        assertThat(body.getWeapon().getDamages()).hasSize(1);
        assertThat(body.getWeight()).isEqualTo(2.0);
        assertThat(body.getValue()).isEqualByComparingTo("50.00");
        assertThat(body.getActions()).singleElement().satisfies(action -> {
            assertThat(action.isWeaponAttack()).isTrue();
            assertThat(action.getDescription()).isEqualTo("Longbow of Dawn");
            assertThat(action.getRange()).isEqualTo(150);
            assertThat(action.getMainAbility()).isEqualTo(Ability.DEX);
        });
    }

    @Test
    void updatingAWeaponUpdatesItsAttack() {
        givenCampaign();
        givenSaveReturnsItsArgument();
        CatalogItem weapon = new CatalogItem();
        weapon.setId(13L);
        weapon.setName("Longbow of Dawn");
        weapon.setCategory(ItemCategory.WEAPON);
        weapon.setRarity(Rarity.RARE);
        weapon.setCampaignId(CAMPAIGN_ID);
        weapon.setWeaponStats(CatalogItemMerger.weaponStatsFrom(longbow()));
        weaponAttackActionSync.sync(weapon);
        when(catalogItemRepository.findById(13L)).thenReturn(Optional.of(weapon));
        CatalogItemRequestDTO request = new CatalogItemRequestDTO();
        request.setName("Longbow of Dusk");

        ResponseEntity<?> response = catalogService.updateCatalogItem(CAMPAIGN_ID, DM_ID, 13L, request);

        CatalogItemDTO body = (CatalogItemDTO) response.getBody();
        assertThat(body.getActions()).singleElement()
                .satisfies(action -> assertThat(action.getDescription()).isEqualTo("Longbow of Dusk"));
    }

    @Test
    void weaponNeedsAnExistingBase() {
        givenCampaign();
        when(baseWeaponRepository.findById(404L)).thenReturn(Optional.empty());
        CatalogItemRequestDTO request = new CatalogItemRequestDTO();
        request.setName("Sword");
        request.setCategory(ItemCategory.WEAPON);
        request.setRarity(Rarity.RARE);

        assertThat(catalogService.createCatalogItem(CAMPAIGN_ID, DM_ID, request).getBody())
                .isEqualTo(Map.of("message", "baseWeaponId is required for WEAPON items"));
        WeaponStatsRequestDTO weapon = new WeaponStatsRequestDTO();
        weapon.setBaseWeaponId(404L);
        request.setWeapon(weapon);
        assertThat(catalogService.createCatalogItem(CAMPAIGN_ID, DM_ID, request).getBody())
                .isEqualTo(Map.of("message", "baseWeaponId does not exist"));
    }

    // --- update ---

    @Test
    void updateKeepsAbsentFieldsAndAppliesSentOnes() {
        givenCampaign();
        givenSaveReturnsItsArgument();
        when(catalogItemRepository.findById(10L)).thenReturn(Optional.of(campaignPotion()));
        CatalogItemRequestDTO request = new CatalogItemRequestDTO();
        request.setRarity(Rarity.UNCOMMON);
        request.setDescription(Optional.empty());

        ResponseEntity<?> response = catalogService.updateCatalogItem(CAMPAIGN_ID, DM_ID, 10L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        CatalogItemDTO body = (CatalogItemDTO) response.getBody();
        assertThat(body.getName()).isEqualTo("Potion");
        assertThat(body.getItemType()).isEqualTo(ItemType.MAGIC_ITEMS);
        assertThat(body.getRarity()).isEqualTo(Rarity.UNCOMMON);
        assertThat(body.getDescription()).isNull();
        assertThat(body.getWeight()).isEqualTo(0.5);
    }

    @Test
    void updateRejectsUnknownOrForeignItemsGlobalItemsAndNonDms() {
        givenCampaign();
        assertThat(catalogService.updateCatalogItem(CAMPAIGN_ID, CO_OWNER_ID, 10L, new CatalogItemRequestDTO())
                .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        when(catalogItemRepository.findById(404L)).thenReturn(Optional.empty());
        assertThat(catalogService.updateCatalogItem(CAMPAIGN_ID, DM_ID, 404L, new CatalogItemRequestDTO())
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        CatalogItem foreign = campaignPotion();
        foreign.setCampaignId(2L);
        when(catalogItemRepository.findById(10L)).thenReturn(Optional.of(foreign));
        assertThat(catalogService.updateCatalogItem(CAMPAIGN_ID, DM_ID, 10L, new CatalogItemRequestDTO())
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        CatalogItem global = new CatalogItem(12L, "Torch", null, ItemType.GEAR, Rarity.COMMON, 1.0);
        when(catalogItemRepository.findById(12L)).thenReturn(Optional.of(global));
        ResponseEntity<?> response = catalogService.updateCatalogItem(CAMPAIGN_ID, DM_ID, 12L, new CatalogItemRequestDTO());
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "global items can't be changed"));
        verify(catalogItemRepository, never()).save(any());
    }

    @Test
    void categoryCantChange() {
        givenCampaign();
        when(catalogItemRepository.findById(10L)).thenReturn(Optional.of(campaignPotion()));
        CatalogItemRequestDTO request = new CatalogItemRequestDTO();
        request.setCategory(ItemCategory.WEAPON);

        ResponseEntity<?> response = catalogService.updateCatalogItem(CAMPAIGN_ID, DM_ID, 10L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "category can't be changed after an item was created"));
    }

    @Test
    void sendingTheSameCategoryIsFine() {
        givenCampaign();
        givenSaveReturnsItsArgument();
        when(catalogItemRepository.findById(10L)).thenReturn(Optional.of(campaignPotion()));
        CatalogItemRequestDTO request = new CatalogItemRequestDTO();
        request.setCategory(ItemCategory.GENERAL_ITEM);

        assertThat(catalogService.updateCatalogItem(CAMPAIGN_ID, DM_ID, 10L, request).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void attunabilityCantChangeWhileTheItemIsInAnInventory() {
        givenCampaign();
        when(catalogItemRepository.findById(10L)).thenReturn(Optional.of(campaignPotion()));
        when(inventoryItemRepository.existsByCatalogItem_Id(10L)).thenReturn(true);
        CatalogItemRequestDTO request = new CatalogItemRequestDTO();
        request.setAttunable(true);

        ResponseEntity<?> response = catalogService.updateCatalogItem(CAMPAIGN_ID, DM_ID, 10L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isEqualTo(Map.of("message",
                "isAttunable can't change while the item is in an inventory; remove it from every inventory first"));
        verify(catalogItemRepository, never()).save(any());
    }

    @Test
    void attunabilityChangesWhenNoInventoryHoldsTheItem() {
        givenCampaign();
        givenSaveReturnsItsArgument();
        when(catalogItemRepository.findById(10L)).thenReturn(Optional.of(campaignPotion()));
        when(inventoryItemRepository.existsByCatalogItem_Id(10L)).thenReturn(false);
        CatalogItemRequestDTO request = new CatalogItemRequestDTO();
        request.setAttunable(true);

        ResponseEntity<?> response = catalogService.updateCatalogItem(CAMPAIGN_ID, DM_ID, 10L, request);

        assertThat(((CatalogItemDTO) response.getBody()).isAttunable()).isTrue();
    }

    @Test
    void sendingTheCurrentAttunabilityDoesNotCheckInventories() {
        givenCampaign();
        givenSaveReturnsItsArgument();
        when(catalogItemRepository.findById(10L)).thenReturn(Optional.of(campaignPotion()));
        CatalogItemRequestDTO request = new CatalogItemRequestDTO();
        request.setAttunable(false);

        assertThat(catalogService.updateCatalogItem(CAMPAIGN_ID, DM_ID, 10L, request).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        verify(inventoryItemRepository, never()).existsByCatalogItem_Id(any());
    }

    @Test
    void swappingTheBaseArmorKeepsTheValues() {
        givenCampaign();
        givenSaveReturnsItsArgument();
        when(catalogItemRepository.findById(11L)).thenReturn(Optional.of(campaignArmor()));
        when(baseArmorRepository.findById(7L)).thenReturn(Optional.of(breastplate()));
        ArmorStatsRequestDTO armor = new ArmorStatsRequestDTO();
        armor.setBaseArmorId(7L);
        CatalogItemRequestDTO request = new CatalogItemRequestDTO();
        request.setArmor(armor);

        ResponseEntity<?> response = catalogService.updateCatalogItem(CAMPAIGN_ID, DM_ID, 11L, request);

        CatalogItemDTO body = (CatalogItemDTO) response.getBody();
        assertThat(body.getArmor().getBaseArmorId()).isEqualTo(7L);
        assertThat(body.getArmor().getArmorType()).isEqualTo(ArmorType.BREASTPLATE);
        assertThat(body.getArmor().getBaseAC()).isEqualTo(13);
    }

    @Test
    void updateRejectsAnUnknownNewBase() {
        givenCampaign();
        when(catalogItemRepository.findById(11L)).thenReturn(Optional.of(campaignArmor()));
        when(baseArmorRepository.findById(404L)).thenReturn(Optional.empty());
        ArmorStatsRequestDTO armor = new ArmorStatsRequestDTO();
        armor.setBaseArmorId(404L);
        CatalogItemRequestDTO request = new CatalogItemRequestDTO();
        request.setArmor(armor);

        assertThat(catalogService.updateCatalogItem(CAMPAIGN_ID, DM_ID, 11L, request).getBody())
                .isEqualTo(Map.of("message", "baseArmorId does not exist"));
    }

    @Test
    void updateRejectsAnInvalidResultWithoutSaving() {
        givenCampaign();
        when(catalogItemRepository.findById(11L)).thenReturn(Optional.of(campaignArmor()));
        ArmorStatsRequestDTO armor = new ArmorStatsRequestDTO();
        armor.setBaseAC(-1);
        CatalogItemRequestDTO request = new CatalogItemRequestDTO();
        request.setArmor(armor);

        ResponseEntity<?> response = catalogService.updateCatalogItem(CAMPAIGN_ID, DM_ID, 11L, request);

        assertThat(response.getBody()).isEqualTo(Map.of("message", "baseAC must not be negative"));
        verify(catalogItemRepository, never()).save(any());
    }

    @Test
    void updateRejectsPartsOfAnotherCategory() {
        givenCampaign();
        when(catalogItemRepository.findById(11L)).thenReturn(Optional.of(campaignArmor()));
        CatalogItemRequestDTO request = new CatalogItemRequestDTO();
        request.setWeapon(new WeaponStatsRequestDTO());

        assertThat(catalogService.updateCatalogItem(CAMPAIGN_ID, DM_ID, 11L, request).getBody())
                .isEqualTo(Map.of("message", "weapon fields are only allowed for WEAPON items"));
    }

    // --- delete ---

    @Test
    void dmDeletesAnUnusedItem() {
        givenCampaign();
        CatalogItem potion = campaignPotion();
        when(catalogItemRepository.findById(10L)).thenReturn(Optional.of(potion));

        ResponseEntity<?> response = catalogService.deleteCatalogItem(CAMPAIGN_ID, DM_ID, 10L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNull();
        verify(catalogItemRepository).delete(potion);
    }

    @Test
    void deleteRejectsGlobalItemsAndNonDms() {
        givenCampaign();
        assertThat(catalogService.deleteCatalogItem(CAMPAIGN_ID, CO_OWNER_ID, 10L).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        CatalogItem global = new CatalogItem(12L, "Torch", null, ItemType.GEAR, Rarity.COMMON, 1.0);
        when(catalogItemRepository.findById(12L)).thenReturn(Optional.of(global));
        ResponseEntity<?> response = catalogService.deleteCatalogItem(CAMPAIGN_ID, DM_ID, 12L);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "global items can't be deleted"));
        verify(catalogItemRepository, never()).delete(any());
    }

    @Test
    void deleteIsRejectedWhileAnythingStillUsesTheItem() {
        givenCampaign();
        when(catalogItemRepository.findById(10L)).thenReturn(Optional.of(campaignPotion()));
        Map<String, String> conflict = Map.of("message",
                "this item is still used by an inventory, an ingredient holding or a recipe; remove it there first");

        when(inventoryItemRepository.existsByCatalogItem_Id(10L)).thenReturn(true);
        assertThat(catalogService.deleteCatalogItem(CAMPAIGN_ID, DM_ID, 10L).getBody()).isEqualTo(conflict);

        when(inventoryItemRepository.existsByCatalogItem_Id(10L)).thenReturn(false);
        when(playerIngredientHoldingRepository.existsByCatalogItem_Id(10L)).thenReturn(true);
        assertThat(catalogService.deleteCatalogItem(CAMPAIGN_ID, DM_ID, 10L).getBody()).isEqualTo(conflict);

        when(playerIngredientHoldingRepository.existsByCatalogItem_Id(10L)).thenReturn(false);
        when(recipeRepository.existsByItemResult_Id(10L)).thenReturn(true);
        assertThat(catalogService.deleteCatalogItem(CAMPAIGN_ID, DM_ID, 10L).getBody()).isEqualTo(conflict);

        when(recipeRepository.existsByItemResult_Id(10L)).thenReturn(false);
        when(recipeIngredientRepository.existsByCatalogItem_Id(10L)).thenReturn(true);
        ResponseEntity<?> response = catalogService.deleteCatalogItem(CAMPAIGN_ID, DM_ID, 10L);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isEqualTo(conflict);

        verify(catalogItemRepository, never()).delete(any());
    }

    @Test
    void itemUsedByABackgroundCannotBeDeleted() {
        givenCampaign();
        when(catalogItemRepository.findById(10L)).thenReturn(Optional.of(campaignPotion()));
        when(backgroundRepository.existsByEquipment_Items_Id(10L)).thenReturn(true);

        ResponseEntity<?> response = catalogService.deleteCatalogItem(CAMPAIGN_ID, DM_ID, 10L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isEqualTo(Map.of("message",
                "this item is used by a background's starting equipment; remove it there first"));
        verify(catalogItemRepository, never()).delete(any());
    }

    @Test
    void deleteOfAnUnknownItemIs404() {
        givenCampaign();
        when(catalogItemRepository.findById(404L)).thenReturn(Optional.empty());

        assertThat(catalogService.deleteCatalogItem(CAMPAIGN_ID, DM_ID, 404L).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void createdItemsAreSavedWithTheCampaignId() {
        givenCampaign();
        givenSaveReturnsItsArgument();

        catalogService.createCatalogItem(CAMPAIGN_ID, DM_ID, generalRequest());

        ArgumentCaptor<CatalogItem> saved = ArgumentCaptor.forClass(CatalogItem.class);
        verify(catalogItemRepository).save(saved.capture());
        assertThat(saved.getValue().getCampaignId()).isEqualTo(CAMPAIGN_ID);
        assertThat(saved.getValue().getId()).isNull();
    }

    private static CatalogItem attunableRingWithAttunedAction() {
        CatalogItem ring = campaignPotion();
        ring.setAttunable(true);
        Action flare = new Action(70L, null, ActionType.ACTION, false, "Flare", null, null, null, null, null,
                new ArrayList<>());
        flare.setCatalogItem(ring);
        flare.setRequiresAttunement(true);
        ring.getActions().add(flare);
        return ring;
    }

    @Test
    void attunabilityCantBeSwitchedOffWhileAttunementOnlyAbilitiesExist() {
        givenCampaign();
        when(catalogItemRepository.findById(10L)).thenReturn(Optional.of(attunableRingWithAttunedAction()));
        when(inventoryItemRepository.existsByCatalogItem_Id(10L)).thenReturn(false);
        CatalogItemRequestDTO request = new CatalogItemRequestDTO();
        request.setAttunable(false);

        ResponseEntity<?> response = catalogService.updateCatalogItem(CAMPAIGN_ID, DM_ID, 10L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isEqualTo(Map.of("message",
                "isAttunable can't be switched off while the item has attunement-only actions or passives"));
        verify(catalogItemRepository, never()).save(any());
    }

    @Test
    void attunabilityCanBeSwitchedOffWhenNoAbilityNeedsIt() {
        givenCampaign();
        givenSaveReturnsItsArgument();
        CatalogItem ring = attunableRingWithAttunedAction();
        ring.getActions().get(0).setRequiresAttunement(false);
        when(catalogItemRepository.findById(10L)).thenReturn(Optional.of(ring));
        when(inventoryItemRepository.existsByCatalogItem_Id(10L)).thenReturn(false);
        CatalogItemRequestDTO request = new CatalogItemRequestDTO();
        request.setAttunable(false);

        ResponseEntity<?> response = catalogService.updateCatalogItem(CAMPAIGN_ID, DM_ID, 10L, request);

        assertThat(((CatalogItemDTO) response.getBody()).isAttunable()).isFalse();
    }
}
