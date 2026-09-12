package org.wolvitor.CharacterSheet.pdfimport;

import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.enums.AlignmentEnum;
import org.wolvitor.enums.SizeEnum;

import java.util.Map;

@Component
public class IdentityAbilitiesImporter {

    public void apply(Map<String, String> fields, Character character) {
        character.setName(fields.getOrDefault("CharacterName", ""));
        character.setSpecies(fields.getOrDefault("RACE", ""));
        character.setBackground(fields.getOrDefault("BACKGROUND", ""));
        character.setGender(fields.getOrDefault("GENDER", ""));
        character.setAge(fields.getOrDefault("AGE", ""));
        character.setSize(parseSize(fields.getOrDefault("SIZE", "")));
        character.setHeight(fields.getOrDefault("HEIGHT", ""));
        character.setWeight(fields.getOrDefault("WEIGHT", ""));
        character.setAlignment(parseAlignment(fields.getOrDefault("ALIGNMENT", "")));
        character.setFaith(fields.getOrDefault("FAITH", ""));
        character.setSkin(fields.getOrDefault("SKIN", ""));
        character.setEyes(fields.getOrDefault("EYES", ""));
        character.setHair(fields.getOrDefault("HAIR", ""));

        character.setStrength(PdfValueParsing.parseSignedInt(fields.getOrDefault("STR", "")));
        character.setDexterity(PdfValueParsing.parseSignedInt(fields.getOrDefault("DEX", "")));
        character.setConstitution(PdfValueParsing.parseSignedInt(fields.getOrDefault("CON", "")));
        character.setIntelligence(PdfValueParsing.parseSignedInt(fields.getOrDefault("INT", "")));
        character.setWisdom(PdfValueParsing.parseSignedInt(fields.getOrDefault("WIS", "")));
        character.setCharisma(PdfValueParsing.parseSignedInt(fields.getOrDefault("CHA", "")));

        character.setSavingThrowStrength(PdfValueParsing.parseSignedInt(fields.getOrDefault("ST Strength", "")));
        character.setSavingThrowDexterity(PdfValueParsing.parseSignedInt(fields.getOrDefault("ST Dexterity", "")));
        character.setSavingThrowConstitution(PdfValueParsing.parseSignedInt(fields.getOrDefault("ST Constitution", "")));
        character.setSavingThrowIntelligence(PdfValueParsing.parseSignedInt(fields.getOrDefault("ST Intelligence", "")));
        character.setSavingThrowWisdom(PdfValueParsing.parseSignedInt(fields.getOrDefault("ST Wisdom", "")));
        character.setSavingThrowCharisma(PdfValueParsing.parseSignedInt(fields.getOrDefault("ST Charisma", "")));

        character.setSavingThrowStrengthProficient(!fields.getOrDefault("StrProf", "").isBlank());
        character.setSavingThrowDexterityProficient(!fields.getOrDefault("DexProf", "").isBlank());
        character.setSavingThrowConstitutionProficient(!fields.getOrDefault("ConProf", "").isBlank());
        character.setSavingThrowIntelligenceProficient(!fields.getOrDefault("IntProf", "").isBlank());
        character.setSavingThrowWisdomProficient(!fields.getOrDefault("WisProf", "").isBlank());
        character.setSavingThrowCharismaProficient(!fields.getOrDefault("ChaProf", "").isBlank());

        character.setSavingThrowModifiers(fields.getOrDefault("SaveModifiers", ""));
        character.setProficiencyBonus(PdfValueParsing.parseSignedInt(fields.getOrDefault("ProfBonus", "")));
    }

    private SizeEnum parseSize(String value) {
        if (value.isBlank()) {
            return null;
        }
        try {
            return SizeEnum.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private AlignmentEnum parseAlignment(String value) {
        if (value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase().replace(' ', '_');
        try {
            return AlignmentEnum.valueOf(normalized);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
