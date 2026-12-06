package org.wolvitor.CharacterSheet.pdfimport;

import org.junit.jupiter.api.Test;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.enums.AlignmentEnum;
import org.wolvitor.enums.SizeEnum;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class IdentityAbilitiesImporterTest {

    private final IdentityAbilitiesImporter importer = new IdentityAbilitiesImporter();

    private Map<String, String> gordonFields() {
        Map<String, String> fields = new HashMap<>();
        fields.put("CharacterName", "Gordon Tumbleweed");
        fields.put("RACE", "Lightfoot Halfling");
        fields.put("BACKGROUND", "Custom Background");
        fields.put("GENDER", "Male");
        fields.put("AGE", "33");
        fields.put("SIZE", "Small");
        fields.put("HEIGHT", "3'2\"");
        fields.put("WEIGHT", "40");
        fields.put("ALIGNMENT", "Lawful Neutral");
        fields.put("FAITH", "Enthrindir");
        fields.put("SKIN", "Tan");
        fields.put("EYES", "Brown");
        fields.put("HAIR", "Grey");
        fields.put("STR", "15");
        fields.put("DEX", "7");
        fields.put("CON", "12");
        fields.put("INT", "12");
        fields.put("WIS", "18");
        fields.put("CHA", "18");
        fields.put("ST Strength", "+2");
        fields.put("ST Dexterity", "-2");
        fields.put("ST Constitution", "+5");
        fields.put("ST Intelligence", "+1");
        fields.put("ST Wisdom", "+8");
        fields.put("ST Charisma", "+8");
        fields.put("StrProf", "");
        fields.put("DexProf", "");
        fields.put("ConProf", "X");
        fields.put("IntProf", "");
        fields.put("WisProf", "X");
        fields.put("ChaProf", "X");
        fields.put("SaveModifiers", "Advantage against being frightened");
        fields.put("ProfBonus", "+4");
        return fields;
    }

    @Test
    void populatesIdentityFields() {
        Character character = new Character();
        importer.apply(gordonFields(), character);

        assertThat(character.getName()).isEqualTo("Gordon Tumbleweed");
        assertThat(character.getSpecies()).isEqualTo("Lightfoot Halfling");
        assertThat(character.getBackground()).isEqualTo("Custom Background");
        assertThat(character.getGender()).isEqualTo("Male");
        assertThat(character.getAge()).isEqualTo("33");
        assertThat(character.getSize()).isEqualTo(SizeEnum.SMALL);
        assertThat(character.getHeight()).isEqualTo("3'2\"");
        assertThat(character.getWeight()).isEqualTo("40");
        assertThat(character.getAlignment()).isEqualTo(AlignmentEnum.LAWFUL_NEUTRAL);
        assertThat(character.getFaith()).isEqualTo("Enthrindir");
        assertThat(character.getSkin()).isEqualTo("Tan");
        assertThat(character.getEyes()).isEqualTo("Brown");
        assertThat(character.getHair()).isEqualTo("Grey");
    }

    @Test
    void populatesAbilitiesAsInts() {
        Character character = new Character();
        importer.apply(gordonFields(), character);

        assertThat(character.getStrength()).isEqualTo(15);
        assertThat(character.getDexterity()).isEqualTo(7);
        assertThat(character.getConstitution()).isEqualTo(12);
        assertThat(character.getIntelligence()).isEqualTo(12);
        assertThat(character.getWisdom()).isEqualTo(18);
        assertThat(character.getCharisma()).isEqualTo(18);
    }

    @Test
    void populatesSavingThrowsAndTheirProficiencyAndModifiersAndProfBonus() {
        Character character = new Character();
        importer.apply(gordonFields(), character);

        // Base-Value is now the raw ability modifier (MUSYNC-142), computed
        // from the imported ability score -- not the PDF's flat total.
        // Gordon: STR 15 (+2), DEX 7 (-2), CON 12 (+1), INT 12 (+1),
        // WIS 18 (+4), CHA 18 (+4). His flat "ST Constitution"/"ST Wisdom"/
        // "ST Charisma" fields ("+5"/"+8"/"+8") already had his +4
        // proficiency bonus baked in for the abilities he's proficient in
        // -- the new Base-Value strips that back out.
        assertThat(character.getSavingThrowStrength()).isEqualTo(2);
        assertThat(character.getSavingThrowDexterity()).isEqualTo(-2);
        assertThat(character.getSavingThrowConstitution()).isEqualTo(1);
        assertThat(character.getSavingThrowIntelligence()).isEqualTo(1);
        assertThat(character.getSavingThrowWisdom()).isEqualTo(4);
        assertThat(character.getSavingThrowCharisma()).isEqualTo(4);
        assertThat(character.isSavingThrowStrengthProficient()).isFalse();
        assertThat(character.isSavingThrowConstitutionProficient()).isTrue();
        assertThat(character.isSavingThrowWisdomProficient()).isTrue();
        assertThat(character.isSavingThrowCharismaProficient()).isTrue();
        assertThat(character.getProficiencyBonus()).isEqualTo(4);
    }

    @Test
    void aBlankOptionalFieldDoesNotFailImportAndLeavesTheFieldUnset() {
        Map<String, String> fields = gordonFields();
        fields.put("BACKGROUND", "");
        fields.put("ALIGNMENT", "");
        fields.put("SIZE", "");
        fields.put("FAITH", "");

        Character character = new Character();
        importer.apply(fields, character);

        assertThat(character.getBackground()).isEmpty();
        assertThat(character.getAlignment()).isNull();
        assertThat(character.getSize()).isNull();
        assertThat(character.getFaith()).isEmpty();
        // the rest of the character still imported normally
        assertThat(character.getName()).isEqualTo("Gordon Tumbleweed");
    }

    @Test
    void anEntirelyMissingFieldIsTreatedTheSameAsBlank() {
        Map<String, String> fields = new HashMap<>();
        fields.put("CharacterName", "Solo Field Character");

        Character character = new Character();
        importer.apply(fields, character);

        assertThat(character.getName()).isEqualTo("Solo Field Character");
        assertThat(character.getSize()).isNull();
        assertThat(character.getStrength()).isNull();
    }
}
