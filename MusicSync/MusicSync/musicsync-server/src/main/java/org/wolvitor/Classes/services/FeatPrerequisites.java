package org.wolvitor.Classes.services;

import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.Classes.entities.FeatPrerequisite;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.Language;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.ToolProficiency;
import org.wolvitor.enums.WeaponProficiency;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

// Feats D9/D15: the prerequisite rules. isProficiency is the request check;
// unmet evaluates a feat's prerequisites against an imported character (A11).
public final class FeatPrerequisites {

    private static final Map<Ability, Function<Character, Integer>> SCORES = Map.of(
            Ability.STR, Character::getStrength,
            Ability.DEX, Character::getDexterity,
            Ability.CON, Character::getConstitution,
            Ability.INT, Character::getIntelligence,
            Ability.WIS, Character::getWisdom,
            Ability.CHA, Character::getCharisma);

    private FeatPrerequisites() {
    }

    // D9: a PROFICIENCY prerequisite names a constant of its category's enum.
    public static boolean isProficiency(ProficiencyCategory category, String value) {
        if (category == null || value == null) {
            return false;
        }
        Enum<?>[] constants = switch (category) {
            case ARMOR -> ArmorProficiency.values();
            case WEAPON -> WeaponProficiency.values();
            case TOOL -> ToolProficiency.values();
            case LANGUAGE -> Language.values(); // grants only; FeatService rejects it as a prerequisite
            case SKILL -> new Enum<?>[0]; // skills are ids, not values
        };
        return Arrays.stream(constants).anyMatch(constant -> constant.name().equals(value));
    }

    // A11: the stored base score (species A2).
    public static Integer abilityScore(Character character, Ability ability) {
        return SCORES.get(ability).apply(character);
    }

    // A11: every class entry's level, linked or not, and at least 1 (species A3).
    public static int totalLevel(Character character) {
        int sum = 0;
        for (var entry : character.getClasses()) {
            if (entry.getLevel() != null) {
                sum += entry.getLevel();
            }
        }
        return Math.max(1, sum);
    }

    // D15: the text of every prerequisite of this row's feat that the
    // character doesn't meet, in list order. TEXT is never checked.
    public static List<String> unmet(Character character, CharacterFeat row) {
        List<String> result = new ArrayList<>();
        if (row.getFeat() == null) {
            return result;
        }
        for (FeatPrerequisite prerequisite : row.getFeat().getPrerequisites()) {
            if (!met(character, row, prerequisite)) {
                result.add(describe(prerequisite));
            }
        }
        return result;
    }

    private static boolean met(Character character, CharacterFeat row, FeatPrerequisite p) {
        return switch (p.getType()) {
            case MIN_LEVEL -> p.getValue() != null && totalLevel(character) >= p.getValue();
            case MIN_ABILITY -> p.getValue() != null && p.getAbilities().stream()
                    .map(ability -> abilityScore(character, ability))
                    .anyMatch(score -> score != null && score >= p.getValue());
            case SPELLCASTING -> hasSpellcasting(character, row);
            case PROFICIENCY -> hasProficiency(character, p.getProficiencyCategory(), p.getProficiencyValue());
            case FEAT -> p.getRequiredFeat() != null && character.getFeats().stream()
                    .anyMatch(other -> other != row && other.getFeat() != null
                            && other.getFeat().getId().equals(p.getRequiredFeat().getId()));
            case TEXT -> true;
        };
    }

    // A11: a class entry with spellcasting rows, a linked species with
    // spellcasting abilities, or another linked feat with an active
    // SPELLCASTING Ability Selection (structural: a tie leaves it unpicked).
    private static boolean hasSpellcasting(Character character, CharacterFeat row) {
        boolean classCaster = character.getClasses().stream()
                .anyMatch(entry -> entry.getSpellcasting() != null && !entry.getSpellcasting().isEmpty());
        boolean speciesCaster = character.getLinkedSpecies() != null
                && !character.getLinkedSpecies().getSpellcastingAbilities().isEmpty();
        boolean featCaster = character.getFeats().stream()
                .filter(other -> other != row)
                .anyMatch(other -> FeatFeatures.activeSelections(other).stream()
                        .anyMatch(FeatFeatures::isSpellcastingSelection));
        return classCaster || speciesCaster || featCaster;
    }

    private static boolean hasProficiency(Character character, ProficiencyCategory category, String value) {
        if (!isProficiency(category, value)) {
            return false;
        }
        return switch (category) {
            case ARMOR -> character.getArmorProficiencies().contains(ArmorProficiency.valueOf(value));
            case WEAPON -> character.getWeaponProficiencies().contains(WeaponProficiency.valueOf(value));
            case TOOL -> character.getToolProficiencies().contains(ToolProficiency.valueOf(value));
            case SKILL, LANGUAGE -> false; // Not used in feat prerequisites (seeding spec D4)
        };
    }

    // A11: the <text> of "Feat '<name>': prerequisite not met: <text>".
    public static String describe(FeatPrerequisite p) {
        return switch (p.getType()) {
            case MIN_LEVEL -> "level " + p.getValue() + "+";
            case MIN_ABILITY -> p.getAbilities().stream().sorted().map(Enum::name)
                    .collect(Collectors.joining(" or ")) + " " + p.getValue() + "+";
            case SPELLCASTING -> "spellcasting";
            case PROFICIENCY -> "proficiency with " + proficiencyLabel(p.getProficiencyCategory(), p.getProficiencyValue());
            case FEAT -> "feat '" + (p.getRequiredFeat() == null ? "?" : p.getRequiredFeat().getName()) + "'";
            case TEXT -> p.getText();
        };
    }

    private static String proficiencyLabel(ProficiencyCategory category, String value) {
        if (!isProficiency(category, value)) {
            return value;
        }
        return switch (category) {
            case ARMOR -> ArmorProficiency.valueOf(value).getDisplayName();
            case WEAPON -> WeaponProficiency.valueOf(value).getDisplayName();
            case TOOL -> ToolProficiency.valueOf(value).getDisplayName();
            case SKILL, LANGUAGE -> value; // Not used in feat prerequisites (seeding spec D4)
        };
    }
}
