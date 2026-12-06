package org.wolvitor.common.utils;

import org.wolvitor.Classes.services.AbilityDtoMapper;
import org.wolvitor.Inventory.entities.BaseArmor;
import org.wolvitor.Inventory.entities.BaseWeapon;
import org.wolvitor.Inventory.entities.ItemArmorStats;
import org.wolvitor.Inventory.entities.ItemWeaponStats;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.dtos.Inventory.ArmorStatsDTO;
import org.wolvitor.dtos.Inventory.WeaponDamageDTO;
import org.wolvitor.dtos.Inventory.WeaponStatsDTO;
import org.wolvitor.dtos.common.CatalogItemDTO;

public class CatalogItemMapper {

    private CatalogItemMapper() {
    }

    public static CatalogItemDTO toDto(CatalogItem entity) {
        if (entity == null) {
            return null;
        }
        CatalogItemDTO dto = new CatalogItemDTO();
        dto.setId(entity.getId());
        dto.setName(entity.getName());
        dto.setDescription(entity.getDescription());
        dto.setCategory(entity.getCategory());
        dto.setItemType(entity.getItemType());
        dto.setRarity(entity.getRarity());
        dto.setWeight(entity.getWeight());
        dto.setCampaignId(entity.getCampaignId());
        dto.setValue(entity.getValue());
        dto.setAttunable(entity.isAttunable());
        dto.setArmor(toDto(entity.getArmorStats()));
        dto.setWeapon(toDto(entity.getWeaponStats()));
        dto.setActions(entity.getActions().stream().map(AbilityDtoMapper::toDto).toList());
        dto.setPassives(entity.getPassives().stream().map(AbilityDtoMapper::toDto).toList());
        return dto;
    }

    public static ArmorStatsDTO toDto(ItemArmorStats stats) {
        if (stats == null) {
            return null;
        }
        BaseArmor base = stats.getBaseArmor();
        return new ArmorStatsDTO(base.getId(), base.getArmorType(), base.getClassification(), stats.getBaseAc(),
                stats.getAbility(), stats.getMaxAbilityBonus(), stats.getFlatBonus(), stats.getStrRequirement(),
                stats.isStealthDisadvantage());
    }

    public static WeaponStatsDTO toDto(ItemWeaponStats stats) {
        if (stats == null) {
            return null;
        }
        BaseWeapon base = stats.getBaseWeapon();
        return new WeaponStatsDTO(base.getId(), base.getWeaponType(), base.isMartial(), base.isRanged(),
                stats.getAttackAbility(), stats.getAttackModifier(),
                stats.getProperties().stream().sorted().toList(),
                stats.getNormalRange(), stats.getLongRange(), stats.getVersatileDie(), stats.getVersatileAmount(),
                stats.getDamages().stream()
                        .map(d -> new WeaponDamageDTO(d.getDie(), d.getAmount(), d.getBaseDamage(), d.getDamageType()))
                        .toList(),
                stats.getMastery());
    }
}
