package org.wolvitor.Inventory.services;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.wolvitor.Inventory.entities.BaseArmor;
import org.wolvitor.Inventory.entities.BaseWeapon;
import org.wolvitor.Inventory.repos.BaseArmorRepository;
import org.wolvitor.Inventory.repos.BaseWeaponRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.common.utils.CampaignAuthUtils;
import org.wolvitor.dtos.Inventory.BaseArmorDTO;
import org.wolvitor.dtos.Inventory.BaseWeaponDTO;
import org.wolvitor.dtos.Inventory.WeaponDamageDTO;

import java.util.Map;
import java.util.Optional;

// Read-only access to the global SRD base armor/weapons (MUSYNC-209). The
// data is the same for every campaign; the campaign only decides who may
// read it (any member -- the DM needs it for the item form, players see it
// through item details).
@Service
@RequiredArgsConstructor
public class BaseEquipmentService {

    private final BaseArmorRepository baseArmorRepository;
    private final BaseWeaponRepository baseWeaponRepository;
    private final CampaignRepository campaignRepository;

    public ResponseEntity<?> listBaseArmors(Long campaignId, Long userId) {
        ResponseEntity<?> accessError = checkMembership(campaignId, userId);
        if (accessError != null) {
            return accessError;
        }
        return ResponseEntity.ok(baseArmorRepository.findAllByOrderByIdAsc().stream()
                .map(BaseEquipmentService::toDto)
                .toList());
    }

    public ResponseEntity<?> listBaseWeapons(Long campaignId, Long userId) {
        ResponseEntity<?> accessError = checkMembership(campaignId, userId);
        if (accessError != null) {
            return accessError;
        }
        return ResponseEntity.ok(baseWeaponRepository.findAllByOrderByIdAsc().stream()
                .map(BaseEquipmentService::toDto)
                .toList());
    }

    static BaseArmorDTO toDto(BaseArmor entity) {
        return new BaseArmorDTO(entity.getId(), entity.getArmorType(), entity.getArmorType().getDisplayName(),
                entity.getClassification(), entity.getBaseAc(), entity.getAbility(), entity.getMaxAbilityBonus(),
                entity.getFlatBonus(), entity.getStrRequirement(), entity.isStealthDisadvantage(),
                entity.getWeight(), entity.getValue());
    }

    static BaseWeaponDTO toDto(BaseWeapon entity) {
        WeaponDamageDTO damage = entity.getDamageType() == null ? null : new WeaponDamageDTO(
                entity.getDamageDie(), entity.getDamageAmount(), entity.getDamageFlat(), entity.getDamageType());
        return new BaseWeaponDTO(entity.getId(), entity.getWeaponType(), entity.getWeaponType().getDisplayName(),
                entity.isMartial(), entity.isRanged(), damage,
                entity.getProperties().stream().sorted().toList(),
                entity.getNormalRange(), entity.getLongRange(), entity.getVersatileDie(), entity.getVersatileAmount(),
                entity.getWeight(), entity.getValue(), entity.getMastery());
    }

    private ResponseEntity<?> checkMembership(Long campaignId, Long userId) {
        Optional<Campaign> campaignOptional = campaignRepository.findById(campaignId);
        if (campaignOptional.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        if (!CampaignAuthUtils.isMember(campaignOptional.get(), userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "only members of this campaign can view base equipment"));
        }
        return null;
    }
}
