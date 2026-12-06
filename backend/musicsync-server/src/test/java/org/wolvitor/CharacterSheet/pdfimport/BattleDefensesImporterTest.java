package org.wolvitor.CharacterSheet.pdfimport;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.DefenseEntry;
import org.wolvitor.CharacterSheet.entities.SenseEntry;
import org.wolvitor.CharacterSheet.entities.SpeedEntry;
import org.wolvitor.enums.DefenseTypes;
import org.wolvitor.enums.Defendables;
import org.wolvitor.enums.SenseType;
import org.wolvitor.enums.SpeedType;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class BattleDefensesImporterTest {

    private final BattleDefensesImporter importer = new BattleDefensesImporter();

    @Test
    void populatesHpInitiativeAndAc() {
        Map<String, String> fields = new HashMap<>();
        fields.put("MaxHP", "83");
        fields.put("CurrentHP", "50");
        fields.put("TempHP", "--");
        fields.put("Init", "-2");
        fields.put("AC", "19");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getMaxHp()).isEqualTo(83);
        assertThat(character.getCurrentHp()).isEqualTo(50);
        assertThat(character.getTempHp()).isZero();
        assertThat(character.getInitiative()).isEqualTo(-2);
        assertThat(character.getArmorClass()).isEqualTo(19);
    }

    @Test
    void blankCurrentHpDefaultsToMaxHp() {
        Map<String, String> fields = new HashMap<>();
        fields.put("MaxHP", "83");
        fields.put("CurrentHP", "");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getCurrentHp()).isEqualTo(83);
    }

    @Test
    void parsesMultiCategoryDefensesStrippingAsterisksAndSkippingUnmatchedTokens() {
        Map<String, String> fields = new HashMap<>();
        fields.put("Defenses", "Resistances - Acid*, Cold*, Poison\nImmunities - Bludgeoning*, Grappled*\nVulnerabilities - Fire*");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getDefenses()).containsExactlyInAnyOrder(
                new DefenseEntry(DefenseTypes.RESISTANCE, Defendables.ACID),
                new DefenseEntry(DefenseTypes.RESISTANCE, Defendables.COLD),
                new DefenseEntry(DefenseTypes.RESISTANCE, Defendables.POISON),
                new DefenseEntry(DefenseTypes.IMMUNITY, Defendables.BLUDGEONING),
                new DefenseEntry(DefenseTypes.IMMUNITY, Defendables.GRAPPLED),
                new DefenseEntry(DefenseTypes.VULNERABILITY, Defendables.FIRE));
    }

    @Test
    void anUnmatchedDefendableTokenIsSkippedSilently() {
        Map<String, String> fields = new HashMap<>();
        fields.put("Defenses", "Immunities - Frightened, Magical Sleep");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getDefenses()).containsExactly(new DefenseEntry(DefenseTypes.IMMUNITY, Defendables.FRIGHTENED));
    }

    @Test
    void blankDefensesFieldLeavesAnEmptyList() {
        Character character = new Character();

        importer.apply(new HashMap<>(), character);

        assertThat(character.getDefenses()).isEmpty();
    }

    @Test
    void parsesSpeedFieldsCreatingOnlyTheMentionedTypes() {
        Map<String, String> fields = new HashMap<>();
        fields.put("Speed", "45 ft. (Walking), 70 ft. (Swimming)");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getSpeeds()).extracting(SpeedEntry::getType, SpeedEntry::getBaseValue)
                .containsExactlyInAnyOrder(
                        tuple(SpeedType.WALKING, 45),
                        tuple(SpeedType.SWIMMING, 70));
    }

    @Test
    void blankSpeedFieldCreatesNoSpeedEntries() {
        Map<String, String> fields = new HashMap<>();
        fields.put("Speed", "");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getSpeeds()).isEmpty();
    }

    @Test
    void parsesRecognizedSensesAndIgnoresAnUnrecognizedOne() {
        Map<String, String> fields = new HashMap<>();
        fields.put("AdditionalSenses", "Darkvision 60 ft., Blindsight 10 ft., Unknown 5 ft.");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getSenses()).extracting(SenseEntry::getType, SenseEntry::getBaseValue)
                .containsExactlyInAnyOrder(
                        tuple(SenseType.DARKVISION, 60),
                        tuple(SenseType.BLINDSIGHT, 10));
    }

    @Test
    void blankAdditionalSensesFieldCreatesNoSenseEntries() {
        Map<String, String> fields = new HashMap<>();
        fields.put("AdditionalSenses", "");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getSenses()).isEmpty();
    }

    @Test
    void populatesPositionalPassivesAndTheInspirationCheckbox() {
        Map<String, String> fields = new HashMap<>();
        fields.put("Passive1", "23");
        fields.put("Passive2", "18");
        fields.put("Passive3", "16");
        fields.put("Inspiration", "X");
        Character character = new Character();

        importer.apply(fields, character);

        assertThat(character.getPassivePerception()).isEqualTo(23);
        assertThat(character.getPassiveInsight()).isEqualTo(18);
        assertThat(character.getPassiveInvestigation()).isEqualTo(16);
        assertThat(character.isHeroicInspiration()).isTrue();
    }

    @Test
    void blankInspirationLeavesHeroicInspirationFalse() {
        Character character = new Character();

        importer.apply(new HashMap<>(), character);

        assertThat(character.isHeroicInspiration()).isFalse();
    }
}
