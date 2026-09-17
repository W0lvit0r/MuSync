package org.wolvitor.common.entitites;

import org.junit.jupiter.api.Test;
import org.wolvitor.Inventory.entities.ItemArmorStats;
import org.wolvitor.Inventory.entities.ItemWeaponStats;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Plain unit tests (no DB): setArmorStats/setWeaponStats refuse to replace an
// already-set, different stats instance -- see the comment on those setters
// in CatalogItem for why (shared primary key via @MapsId).
class CatalogItemTest {

    @Test
    void replacingArmorStatsWithADifferentInstanceThrows() {
        CatalogItem item = new CatalogItem();
        item.setArmorStats(new ItemArmorStats());

        assertThatThrownBy(() -> item.setArmorStats(new ItemArmorStats()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("an item's armor stats are created once; change their fields instead");
    }

    @Test
    void replacingWeaponStatsWithADifferentInstanceThrows() {
        CatalogItem item = new CatalogItem();
        item.setWeaponStats(new ItemWeaponStats());

        assertThatThrownBy(() -> item.setWeaponStats(new ItemWeaponStats()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("an item's weapon stats are created once; change their fields instead");
    }

    @Test
    void settingTheSameArmorStatsInstanceAgainIsFine() {
        CatalogItem item = new CatalogItem();
        ItemArmorStats stats = new ItemArmorStats();
        item.setArmorStats(stats);

        item.setArmorStats(stats);

        assertThat(item.getArmorStats()).isSameAs(stats);
    }

    @Test
    void settingTheSameWeaponStatsInstanceAgainIsFine() {
        CatalogItem item = new CatalogItem();
        ItemWeaponStats stats = new ItemWeaponStats();
        item.setWeaponStats(stats);

        item.setWeaponStats(stats);

        assertThat(item.getWeaponStats()).isSameAs(stats);
    }

    @Test
    void clearingArmorStatsToNullThenSettingANewOneIsFine() {
        CatalogItem item = new CatalogItem();
        item.setArmorStats(new ItemArmorStats());

        item.setArmorStats(null);
        ItemArmorStats replacement = new ItemArmorStats();
        item.setArmorStats(replacement);

        assertThat(item.getArmorStats()).isSameAs(replacement);
    }

    @Test
    void clearingWeaponStatsToNullThenSettingANewOneIsFine() {
        CatalogItem item = new CatalogItem();
        item.setWeaponStats(new ItemWeaponStats());

        item.setWeaponStats(null);
        ItemWeaponStats replacement = new ItemWeaponStats();
        item.setWeaponStats(replacement);

        assertThat(item.getWeaponStats()).isSameAs(replacement);
    }
}
