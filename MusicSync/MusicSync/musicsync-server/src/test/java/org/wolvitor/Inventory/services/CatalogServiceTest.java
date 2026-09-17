package org.wolvitor.Inventory.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.repos.CatalogItemRepository;
import org.wolvitor.dtos.Inventory.CreateCatalogItemRequestDTO;
import org.wolvitor.dtos.common.CatalogItemDTO;
import org.wolvitor.enums.ItemCategory;
import org.wolvitor.enums.ItemType;
import org.wolvitor.enums.Rarity;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CatalogServiceTest {

    @Mock
    private CatalogItemRepository catalogItemRepository;

    @Mock
    private CampaignRepository campaignRepository;

    @InjectMocks
    private CatalogService catalogService;

    private Campaign campaignWithOwner(long ownerId) {
        User owner = new User(ownerId, "DM", "dm@example.invalid", null, null, true, null);
        return new Campaign(1L, "Test Campaign", "code", Collections.singletonList(owner), owner, Collections.emptyList(), null);
    }

    @Test
    void listCatalogMapsRepositoryResultsToDto() {
        CatalogItem sword = new CatalogItem(1L, "Longsword", "A basic steel longsword.", ItemType.GEAR, Rarity.COMMON, 3.0);
        when(catalogItemRepository.findVisibleToCampaign(eq(1L), isNull(), isNull())).thenReturn(List.of(sword));

        List<CatalogItemDTO> result = catalogService.listCatalog(1L, null, null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Longsword");
    }

    @Test
    void listCatalogPassesCategoryThrough() {
        when(catalogItemRepository.findVisibleToCampaign(eq(1L), isNull(), eq(ItemType.GEAR))).thenReturn(List.of());

        catalogService.listCatalog(1L, null, ItemType.GEAR);

        verify(catalogItemRepository).findVisibleToCampaign(1L, null, ItemType.GEAR);
    }

    @Test
    void createCatalogItemByDmSucceeds() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(catalogItemRepository.save(any(CatalogItem.class))).thenAnswer(invocation -> {
            CatalogItem toSave = invocation.getArgument(0);
            toSave.setId(5L);
            return toSave;
        });

        CreateCatalogItemRequestDTO request = new CreateCatalogItemRequestDTO("Homebrew Blade", "A custom sword.", ItemType.GEAR, Rarity.RARE, 4.0);
        ResponseEntity<?> response = catalogService.createCatalogItem(1L, 99L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        CatalogItemDTO body = (CatalogItemDTO) response.getBody();
        assertThat(body.getId()).isEqualTo(5L);
        assertThat(body.getCampaignId()).isEqualTo(1L);
        assertThat(body.getName()).isEqualTo("Homebrew Blade");
    }

    @Test
    void createCatalogItemByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        CreateCatalogItemRequestDTO request = new CreateCatalogItemRequestDTO("Homebrew Blade", null, ItemType.GEAR, null, null);
        ResponseEntity<?> response = catalogService.createCatalogItem(1L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void createCatalogItemMissingNameIsBadRequest() {
        CreateCatalogItemRequestDTO request = new CreateCatalogItemRequestDTO(null, null, ItemType.GEAR, null, null);
        ResponseEntity<?> response = catalogService.createCatalogItem(1L, 99L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void createCatalogItemMissingItemTypeIsBadRequest() {
        CreateCatalogItemRequestDTO request = new CreateCatalogItemRequestDTO("Homebrew Blade", null, null, null, null);
        ResponseEntity<?> response = catalogService.createCatalogItem(1L, 99L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void createCatalogItemCampaignNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());

        CreateCatalogItemRequestDTO request = new CreateCatalogItemRequestDTO("Homebrew Blade", null, ItemType.GEAR, null, null);
        ResponseEntity<?> response = catalogService.createCatalogItem(1L, 99L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void createCatalogItemBuildsAGeneralItemAndDefaultsRarityToUnknown() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(catalogItemRepository.save(any(CatalogItem.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CreateCatalogItemRequestDTO request = new CreateCatalogItemRequestDTO("Rope", null, ItemType.GEAR, null, 10.0);
        ResponseEntity<?> response = catalogService.createCatalogItem(1L, 99L, request);

        CatalogItemDTO body = (CatalogItemDTO) response.getBody();
        assertThat(body.getCategory()).isEqualTo(ItemCategory.GENERAL_ITEM);
        assertThat(body.getItemType()).isEqualTo(ItemType.GEAR);
        assertThat(body.getRarity()).isEqualTo(Rarity.UNKNOWN);
    }
}
