package org.wolvitor.common.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.enums.ItemCategory;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class CatalogItemRepositoryTest {

    @Autowired
    private CatalogItemRepository catalogItemRepository;

    @Test
    void savesAndFindsCatalogItemWithAllFields() {
        CatalogItem item = new CatalogItem(
                null,
                "Iron Sword",
                "A basic iron sword.",
                ItemCategory.GEAR,
                "Common",
                3.0
        );

        CatalogItem saved = catalogItemRepository.save(item);
        Optional<CatalogItem> found = catalogItemRepository.findById(saved.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getName()).isEqualTo("Iron Sword");
        assertThat(found.get().getDescription()).isEqualTo("A basic iron sword.");
        assertThat(found.get().getCategory()).isEqualTo(ItemCategory.GEAR);
        assertThat(found.get().getRarity()).isEqualTo("Common");
        assertThat(found.get().getWeight()).isEqualTo(3.0);
    }

    @Test
    void savesAndFindsCatalogItemWithOptionalFieldsNull() {
        CatalogItem item = new CatalogItem(
                null,
                "Mystery Ingredient",
                null,
                ItemCategory.INGREDIENTS,
                null,
                null
        );

        CatalogItem saved = catalogItemRepository.save(item);
        Optional<CatalogItem> found = catalogItemRepository.findById(saved.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getDescription()).isNull();
        assertThat(found.get().getRarity()).isNull();
        assertThat(found.get().getWeight()).isNull();
    }
}
