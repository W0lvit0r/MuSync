package org.wolvitor.CharacterSheet.pdfimport;

import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.utils.CharacterMath;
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

        // Base-Value is the raw ability modifier (MUSYNC-142), not the
        // PDF's flat "ST <Ability>" total -- that total may already have
        // the proficiency bonus (and any homebrew modifiers) baked in, and
        // re-deriving from the ability score avoids trying to reverse
        // those back out.
        character.setSavingThrowStrength(abilityModifierOrNull(character.getStrength()));
        character.setSavingThrowDexterity(abilityModifierOrNull(character.getDexterity()));
        character.setSavingThrowConstitution(abilityModifierOrNull(character.getConstitution()));
        character.setSavingThrowIntelligence(abilityModifierOrNull(character.getIntelligence()));
        character.setSavingThrowWisdom(abilityModifierOrNull(character.getWisdom()));
        character.setSavingThrowCharisma(abilityModifierOrNull(character.getCharisma()));

        character.setSavingThrowStrengthProficient(!fields.getOrDefault("StrProf", "").isBlank());
        character.setSavingThrowDexterityProficient(!fields.getOrDefault("DexProf", "").isBlank());
        character.setSavingThrowConstitutionProficient(!fields.getOrDefault("ConProf", "").isBlank());
        character.setSavingThrowIntelligenceProficient(!fields.getOrDefault("IntProf", "").isBlank());
        character.setSavingThrowWisdomProficient(!fields.getOrDefault("WisProf", "").isBlank());
        character.setSavingThrowCharismaProficient(!fields.getOrDefault("ChaProf", "").isBlank());

        character.setProficiencyBonus(PdfValueParsing.parseSignedInt(fields.getOrDefault("ProfBonus", "")));
    }

    private Integer abilityModifierOrNull(Integer abilityScore) {
        return abilityScore == null ? null : CharacterMath.abilityModifier(abilityScore);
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
