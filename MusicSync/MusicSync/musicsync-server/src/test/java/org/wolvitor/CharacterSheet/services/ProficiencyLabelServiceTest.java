package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.Test;
import org.wolvitor.dtos.CharacterSheet.ProficiencyLabelsDTO;
import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.Language;
import org.wolvitor.enums.ToolProficiency;
import org.wolvitor.enums.WeaponProficiency;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

// MUSYNC-250. The four proficiency enums already carry the PHB display
// strings; nothing serialized them, so the character payload shipped bare
// constants (HEAVY_ARMOR) and the frontend had nothing to render with.
// These tests pin "every constant, with the enum's own displayName" rather
// than a hand-written expected list -- a hardcoded list silently stops
// covering an enum the moment someone adds a constant, which has already
// happened once (ToolProficiency.HERBALISM_KIT).
class ProficiencyLabelServiceTest {

    private final ProficiencyLabelService service = new ProficiencyLabelService();

    @Test
    void armorLabelsCoverEveryConstantWithItsDisplayName() {
        ProficiencyLabelsDTO labels = service.getLabels();

        assertThat(labels.getArmorProficiencies())
                .isEqualTo(expected(ArmorProficiency.values(), ArmorProficiency::getDisplayName));
    }

    @Test
    void weaponLabelsCoverEveryConstantWithItsDisplayName() {
        ProficiencyLabelsDTO labels = service.getLabels();

        assertThat(labels.getWeaponProficiencies())
                .isEqualTo(expected(WeaponProficiency.values(), WeaponProficiency::getDisplayName));
    }

    @Test
    void toolLabelsCoverEveryConstantWithItsDisplayName() {
        ProficiencyLabelsDTO labels = service.getLabels();

        assertThat(labels.getToolProficiencies())
                .isEqualTo(expected(ToolProficiency.values(), ToolProficiency::getDisplayName));
    }

    @Test
    void languageLabelsCoverEveryConstantWithItsDisplayName() {
        ProficiencyLabelsDTO labels = service.getLabels();

        assertThat(labels.getLanguages())
                .isEqualTo(expected(Language.values(), Language::getDisplayName));
    }

    // The names the frontend would be likeliest to mangle if it built labels
    // by prettifying the constant itself: an internal comma, an apostrophe,
    // and a constant whose word order differs from its display name.
    @Test
    void awkwardDisplayNamesSurviveVerbatim() {
        ProficiencyLabelsDTO labels = service.getLabels();

        assertThat(labels.getWeaponProficiencies()).containsEntry("CROSSBOW_LIGHT", "Crossbow, Light");
        assertThat(labels.getToolProficiencies()).containsEntry("ALCHEMISTS_SUPPLIES", "Alchemist's Supplies");
        assertThat(labels.getLanguages()).containsEntry("THIEVES_CANT", "Thieves' Cant");
    }

    private static <E extends Enum<E>> Map<String, String> expected(E[] values, Function<E, String> displayName) {
        return Arrays.stream(values).collect(Collectors.toMap(Enum::name, displayName));
    }
}
