package org.wolvitor.Inventory.controller;

import org.wolvitor.common.auth.AuthContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.wolvitor.Inventory.services.BaseEquipmentService;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.dtos.Inventory.BaseArmorDTO;
import org.wolvitor.dtos.Inventory.BaseWeaponDTO;
import org.wolvitor.dtos.Inventory.WeaponDamageDTO;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BaseEquipmentController.class)
class BaseEquipmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BaseEquipmentService baseEquipmentService;

    @MockitoBean
    private JwtInterceptor jwtInterceptor;

    @Test
    void getBaseArmorsReturnsTheWireShape() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        BaseArmorDTO hide = new BaseArmorDTO(3L, ArmorType.HIDE, "Hide", ArmorClassification.MEDIUM, 12, Ability.DEX,
                2, 0, null, false, 12.0, new BigDecimal("10.00"));
        doReturn(ResponseEntity.ok(List.of(hide))).when(baseEquipmentService).listBaseArmors(eq(1L), eq(5L));

        mockMvc.perform(get("/api/1/base-armors").requestAttr(AuthContext.CURRENT_USER_ID, 5L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].armorType").value("HIDE"))
                .andExpect(jsonPath("$[0].name").value("Hide"))
                .andExpect(jsonPath("$[0].baseAC").value(12))
                .andExpect(jsonPath("$[0].maxAbilityBonus").value(2))
                .andExpect(jsonPath("$[0].stealthDisadvantage").value(false))
                .andExpect(jsonPath("$[0].value").value(10.00));
    }

    @Test
    void getBaseWeaponsReturnsTheWireShape() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        BaseWeaponDTO spear = new BaseWeaponDTO(7L, WeaponType.SPEAR, "Spear", false, false,
                new WeaponDamageDTO(DamageDie.D6, 1, null, DamageTypes.PIERCING),
                List.of(WeaponProperty.THROWN, WeaponProperty.VERSATILE), 20, 60, DamageDie.D8, 1, 3.0,
                new BigDecimal("1.00"), WeaponMastery.SAP);
        doReturn(ResponseEntity.ok(List.of(spear))).when(baseEquipmentService).listBaseWeapons(eq(1L), eq(5L));

        mockMvc.perform(get("/api/1/base-weapons").requestAttr(AuthContext.CURRENT_USER_ID, 5L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].weaponType").value("SPEAR"))
                .andExpect(jsonPath("$[0].martial").value(false))
                .andExpect(jsonPath("$[0].ranged").value(false))
                .andExpect(jsonPath("$[0].damage.die").value("D6"))
                .andExpect(jsonPath("$[0].damage.damageType").value("PIERCING"))
                .andExpect(jsonPath("$[0].properties[1]").value("VERSATILE"))
                .andExpect(jsonPath("$[0].versatileDie").value("D8"))
                .andExpect(jsonPath("$[0].mastery").value("SAP"));
    }

    @Test
    void forbiddenAndNotFoundComeFromTheService() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);
        doReturn(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "nope")))
                .when(baseEquipmentService).listBaseArmors(eq(1L), eq(42L));
        doReturn(ResponseEntity.notFound().build())
                .when(baseEquipmentService).listBaseWeapons(eq(9L), eq(42L));

        mockMvc.perform(get("/api/1/base-armors").requestAttr(AuthContext.CURRENT_USER_ID, 42L))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("nope"));
        mockMvc.perform(get("/api/9/base-weapons").requestAttr(AuthContext.CURRENT_USER_ID, 42L))
                .andExpect(status().isNotFound());
    }

    @Test
    void unauthenticatedRequestIsRejected() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);

        mockMvc.perform(get("/api/1/base-armors")).andExpect(status().isUnauthorized());
    }

    @Test
    void thereAreNoWriteRoutes() throws Exception {
        when(jwtInterceptor.preHandle(any(), any(), any())).thenReturn(true);

        mockMvc.perform(post("/api/1/base-armors").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(put("/api/1/base-weapons").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(delete("/api/1/base-weapons").requestAttr(AuthContext.CURRENT_USER_ID, 99L))
                .andExpect(status().isMethodNotAllowed());
    }
}
