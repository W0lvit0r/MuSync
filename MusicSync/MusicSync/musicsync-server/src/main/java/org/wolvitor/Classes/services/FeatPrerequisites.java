package org.wolvitor.Classes.services;

import org.wolvitor.CharacterSheet.derived.CharacterChoices;
import org.wolvitor.CharacterSheet.derived.DerivedSheet;
import org.wolvitor.CharacterSheet.derived.SheetCalculator;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.FeatPrerequisite;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.Language;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.ToolProficiency;
import org.wolvitor.enums.WeaponProficiency;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
    // The PDF import: the character's stored numbers and sets (B2a P1).
    public static List<String> unmet(Character character, CharacterFeat row) {
        if (row.getFeat() == null) {
            return new ArrayList<>();
        }
        Map<Ability, Integer> scores = new EnumMap<>(Ability.class);
        for (Ability ability : Ability.values()) {
            Integer score = abilityScore(character, ability);
            if (score != null) {
                scores.put(ability, score);
            }
        }
        List<CharacterFeat> others = character.getFeats().stream().filter(other -> other != row).toList();
        State state = new State(totalLevel(character), scores,
                new HashSet<>(character.getArmorProficiencies()), new HashSet<>(character.getWeaponProficiencies()),
                new HashSet<>(character.getToolProficiencies()),
                hasSpellcasting(character, others, false), featIds(others));
        return unmet(row.getFeat(), state);
    }

    // B2b F6: what a feat's prerequisites are checked against.
    public record State(int totalLevel, Map<Ability, Integer> scores, Set<ArmorProficiency> armor,
                        Set<WeaponProficiency> weapons, Set<ToolProficiency> tools, boolean spellcasting,
                        Set<Long> otherFeatIds) {
    }

    // B2b F6: the character as derived without this row's own effects; the
    // other feats are the other active rows.
    public static State derivedState(Character character, CharacterFeat row, SheetCalculator calculator) {
        DerivedSheet sheet = calculator.deriveWithout(character, row);
        Map<Ability, Integer> scores = new EnumMap<>(Ability.class);
        sheet.abilityScores().forEach((ability, derived) -> scores.put(ability, derived.value()));
        List<CharacterFeat> others = CharacterChoices.activeFeats(character).stream()
                .filter(other -> other != row).toList();
        return new State(totalLevel(character), scores, new HashSet<>(sheet.armorProficiencies()),
                new HashSet<>(sheet.weaponProficiencies()), new HashSet<>(sheet.toolProficiencies()),
                hasSpellcasting(character, others, true), featIds(others));
    }

    public static List<String> unmet(Feat feat, State state) {
        List<String> result = new ArrayList<>();
        for (FeatPrerequisite prerequisite : feat.getPrerequisites()) {
            if (!met(state, prerequisite)) {
                result.add(describe(prerequisite));
            }
        }
        return result;
    }

    private static Set<Long> featIds(List<CharacterFeat> rows) {
        Set<Long> ids = new HashSet<>();
        for (CharacterFeat other : rows) {
            if (other.getFeat() != null && other.getFeat().getId() != null) {
                ids.add(other.getFeat().getId());
            }
        }
        return ids;
    }

    private static boolean met(State state, FeatPrerequisite p) {
        return switch (p.getType()) {
            case MIN_LEVEL -> p.getValue() != null && state.totalLevel() >= p.getValue();
            case MIN_ABILITY -> p.getValue() != null && p.getAbilities().stream()
                    .map(state.scores()::get)
                    .anyMatch(score -> score != null && score >= p.getValue());
            case SPELLCASTING -> state.spellcasting();
            case PROFICIENCY -> hasProficiency(state, p.getProficiencyCategory(), p.getProficiencyValue());
            case FEAT -> p.getRequiredFeat() != null && state.otherFeatIds().contains(p.getRequiredFeat().getId());
            case TEXT -> true;
        };
    }

    // A11: a class entry with spellcasting rows, a linked species with
    // spellcasting abilities, or another linked feat with an active
    // SPELLCASTING Ability Selection (structural: a tie leaves it unpicked).
    // B2b P3: the derived check also counts a class or subclass whose caster
    // progression is set and not NONE (the import has no such source).
    private static boolean hasSpellcasting(Character character, List<CharacterFeat> others,
                                           boolean byProgression) {
        boolean classCaster = character.getClasses().stream()
                .anyMatch(entry -> entry.getSpellcasting() != null && !entry.getSpellcasting().isEmpty()
                        || byProgression && progressesSpells(entry));
        boolean speciesCaster = character.getLinkedSpecies() != null
                && !character.getLinkedSpecies().getSpellcastingAbilities().isEmpty();
        boolean featCaster = others.stream()
                .anyMatch(other -> FeatFeatures.activeSelections(other).stream()
                        .anyMatch(FeatFeatures::isSpellcastingSelection));
        return classCaster || speciesCaster || featCaster;
    }

    private static boolean progressesSpells(Class entry) {
        CasterProgression own = entry.getLinkedClass() == null ? null : entry.getLinkedClass().getCasterProgression();
        CasterProgression sub = entry.getLinkedSubclass() == null ? null
                : entry.getLinkedSubclass().getCasterProgression();
        return own != null && own != CasterProgression.NONE || sub != null && sub != CasterProgression.NONE;
    }

    private static boolean hasProficiency(State state, ProficiencyCategory category, String value) {
        if (!isProficiency(category, value)) {
            return false;
        }
        return switch (category) {
            case ARMOR -> state.armor().contains(ArmorProficiency.valueOf(value));
            case WEAPON -> state.weapons().contains(WeaponProficiency.valueOf(value));
            case TOOL -> state.tools().contains(ToolProficiency.valueOf(value));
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
