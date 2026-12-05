package org.wolvitor.Inventory.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.Inventory.entities.BaseArmor;
import org.wolvitor.Inventory.entities.BaseWeapon;
import org.wolvitor.Inventory.repos.BaseArmorRepository;
import org.wolvitor.Inventory.repos.BaseWeaponRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.dtos.Inventory.BaseArmorDTO;
import org.wolvitor.dtos.Inventory.BaseWeaponDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ArmorClassification;
import org.wolvitor.enums.ArmorType;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.WeaponMastery;
import org.wolvitor.enums.WeaponProperty;
import org.wolvitor.enums.WeaponType;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BaseEquipmentServiceTest {

    @Mock
    private BaseArmorRepository baseArmorRepository;

    @Mock
    private BaseWeaponRepository baseWeaponRepository;

    @Mock
    private CampaignRepository campaignRepository;

    @InjectMocks
    private BaseEquipmentService baseEquipmentService;

    private Campaign campaign() {
        User dm = new User(99L, "DM", "dm@example.invalid", null, null, true, null, null);
        User player = new User(5L, "Player", "p@example.invalid", null, null, true, null, null);
        return new Campaign(1L, "Test Campaign", "code", List.of(dm, player), dm, List.of(), null);
    }

    private BaseArmor hide() {
        return new BaseArmor(3L, ArmorType.HIDE, ArmorClassification.MEDIUM, 12, Ability.DEX, 2, 0, null, false,
                12.0, new BigDecimal("10.00"));
    }

    private BaseWeapon spear() {
        return new BaseWeapon(7L, WeaponType.SPEAR, false, false, DamageDie.D6, 1, null, DamageTypes.PIERCING,
                Set.of(WeaponProperty.VERSATILE, WeaponProperty.THROWN), 20, 60, DamageDie.D8, 1, 3.0,
                new BigDecimal("1.00"), WeaponMastery.SAP);
    }

    private BaseWeapon net() {
        return new BaseWeapon(8L, WeaponType.NET, true, true, DamageDie.NONE, 0, null, null,
                Set.of(WeaponProperty.SPECIAL, WeaponProperty.THROWN), 5, 15, null, null, 3.0,
                new BigDecimal("1.00"));
    }

    @Test
    void memberGetsBaseArmors() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaign()));
        when(baseArmorRepository.findAllByOrderByIdAsc()).thenReturn(List.of(hide()));

        ResponseEntity<?> response = baseEquipmentService.listBaseArmors(1L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        @SuppressWarnings("unchecked")
        List<BaseArmorDTO> body = (List<BaseArmorDTO>) response.getBody();
        BaseArmorDTO dto = body.get(0);
        assertThat(dto.getId()).isEqualTo(3L);
        assertThat(dto.getArmorType()).isEqualTo(ArmorType.HIDE);
        assertThat(dto.getName()).isEqualTo("Hide");
        assertThat(dto.getClassification()).isEqualTo(ArmorClassification.MEDIUM);
        assertThat(dto.getBaseAC()).isEqualTo(12);
        assertThat(dto.getAbility()).isEqualTo(Ability.DEX);
        assertThat(dto.getMaxAbilityBonus()).isEqualTo(2);
        assertThat(dto.getStrRequirement()).isNull();
        assertThat(dto.getValue()).isEqualByComparingTo("10.00");
    }

    @Test
    void memberGetsBaseWeaponsWithSortedPropertiesAndDamage() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaign()));
        when(baseWeaponRepository.findAllByOrderByIdAsc()).thenReturn(List.of(spear(), net()));

        ResponseEntity<?> response = baseEquipmentService.listBaseWeapons(1L, 99L);

        @SuppressWarnings("unchecked")
        List<BaseWeaponDTO> body = (List<BaseWeaponDTO>) response.getBody();
        BaseWeaponDTO spear = body.get(0);
        assertThat(spear.getName()).isEqualTo("Spear");
        assertThat(spear.getProperties()).containsExactly(WeaponProperty.THROWN, WeaponProperty.VERSATILE);
        assertThat(spear.getDamage().getDie()).isEqualTo(DamageDie.D6);
        assertThat(spear.getDamage().getAmount()).isEqualTo(1);
        assertThat(spear.getDamage().getBaseDamage()).isNull();
        assertThat(spear.getDamage().getDamageType()).isEqualTo(DamageTypes.PIERCING);
        assertThat(spear.getVersatileDie()).isEqualTo(DamageDie.D8);
        assertThat(spear.getNormalRange()).isEqualTo(20);
        assertThat(spear.getMastery()).isEqualTo(WeaponMastery.SAP);

        BaseWeaponDTO net = body.get(1);
        assertThat(net.getDamage()).isNull();
        assertThat(net.isMartial()).isTrue();
        assertThat(net.isRanged()).isTrue();
        assertThat(net.getMastery()).isNull();
    }

    @Test
    void unknownCampaignIs404BeforeTheMembershipCheck() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());

        assertThat(baseEquipmentService.listBaseArmors(1L, 5L).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(baseEquipmentService.listBaseWeapons(1L, 5L).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        verifyNoInteractions(baseArmorRepository, baseWeaponRepository);
    }

    @Test
    void nonMemberIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaign()));

        ResponseEntity<?> armors = baseEquipmentService.listBaseArmors(1L, 42L);
        ResponseEntity<?> weapons = baseEquipmentService.listBaseWeapons(1L, 42L);

        assertThat(armors.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(armors.getBody()).isEqualTo(Map.of("message", "only members of this campaign can view base equipment"));
        assertThat(weapons.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verifyNoInteractions(baseArmorRepository, baseWeaponRepository);
    }
}
