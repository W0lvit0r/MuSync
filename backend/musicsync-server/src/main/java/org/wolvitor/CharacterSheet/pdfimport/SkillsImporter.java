package org.wolvitor.CharacterSheet.pdfimport;

import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.CharacterSheet.utils.CharacterMath;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CharacterSheetView;
import org.wolvitor.enums.ProficencyLevel;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class SkillsImporter {

    private record StandardSkill(String displayName, String modifierField, String profField) {
    }

    // Modifier/Prof field-name pairs verified directly against real D&D
    // Beyond exports -- several don't follow a "<Skill>"/"<Skill>Prof"
    // template (Animal Handling's prof field is "AnimalHandlingProf", not
    // "AnimalProf"; Sleight of Hand's two fields use different casing).
    // See the design doc's field-name table for the source of each entry.
    private static final List<StandardSkill> STANDARD_SKILLS = List.of(
            new StandardSkill("Acrobatics", "Acrobatics", "AcrobaticsProf"),
            new StandardSkill("Animal Handling", "Animal", "AnimalHandlingProf"),
            new StandardSkill("Arcana", "Arcana", "ArcanaProf"),
            new StandardSkill("Athletics", "Athletics", "AthleticsProf"),
            new StandardSkill("Deception", "Deception", "DeceptionProf"),
            new StandardSkill("History", "History", "HistoryProf"),
            new StandardSkill("Insight", "Insight", "InsightProf"),
            new StandardSkill("Intimidation", "Intimidation", "IntimidationProf"),
            new StandardSkill("Investigation", "Investigation", "InvestigationProf"),
            new StandardSkill("Medicine", "Medicine", "MedicineProf"),
            new StandardSkill("Nature", "Nature", "NatureProf"),
            new StandardSkill("Perception", "Perception", "PerceptionProf"),
            new StandardSkill("Performance", "Performance", "PerformanceProf"),
            new StandardSkill("Persuasion", "Persuasion", "PersuasionProf"),
            new StandardSkill("Religion", "Religion", "ReligionProf"),
            new StandardSkill("Sleight of Hand", "SleightofHand", "SleightOfHandProf"),
            new StandardSkill("Stealth", "Stealth", "StealthProf"),
            new StandardSkill("Survival", "Survival", "SurvivalProf")
    );

    private static final Pattern CUSTOM_SKILL_NAME = Pattern.compile("^(.*)\\(([A-Za-z]+)\\)\\s*$");

    private final SkillDefinitionRepository skillDefinitionRepository;

    public SkillsImporter(SkillDefinitionRepository skillDefinitionRepository) {
        this.skillDefinitionRepository = skillDefinitionRepository;
    }

    public Set<CharacterSkill> importSkills(Map<String, String> fields, Character character) {
        Set<CharacterSkill> skills = new HashSet<>();
        for (StandardSkill standardSkill : STANDARD_SKILLS) {
            SkillDefinition definition = skillDefinitionRepository.findByNameIgnoreCase(standardSkill.displayName())
                    .orElseThrow(() -> new IllegalStateException(
                            "SkillDefinition not seeded for standard skill: " + standardSkill.displayName()));
            Integer flatModifier = PdfValueParsing.parseSignedInt(fields.getOrDefault(standardSkill.modifierField(), ""));
            ProficencyLevel proficiency = parseProficiency(fields.getOrDefault(standardSkill.profField(), ""));
            Ability governingAbility = inferGoverningAbility(
                    character, flatModifier, proficiency, definition.getMainAbility(), standardSkill.displayName());
            skills.add(newSkill(character, definition, governingAbility, proficiency));
        }
        for (int i = 1; i <= 3; i++) {
            String rawName = fields.getOrDefault("CustomSkill" + i, "");
            if (rawName.isBlank()) {
                continue;
            }
            Matcher matcher = CUSTOM_SKILL_NAME.matcher(rawName.trim());
            String name = matcher.matches() ? matcher.group(1).trim() : rawName.trim();
            Ability parsedAbility = matcher.matches() ? parseAbility(matcher.group(2)) : null;
            // A custom skill's SkillDefinition is usually brand new (never
            // seeded) -- saved explicitly here since CharacterSkill.skillDefinition
            // has no cascade (see that field's comment in Task 3). But a
            // player-typed name can collide with an existing definition (a
            // standard skill's name, or another user's earlier custom skill
            // of the same name) -- findByNameIgnoreCase returns Optional, so
            // saving a second row unconditionally would leave two rows
            // sharing a name and break every future lookup for it with
            // IncorrectResultSizeDataAccessException. Reuse the existing
            // definition when one already matches instead.
            SkillDefinition definition = skillDefinitionRepository.findByNameIgnoreCase(name)
                    .orElseGet(() -> skillDefinitionRepository.save(
                            new SkillDefinition(null, name, parsedAbility, Set.<CharacterSheetView>of())));
            ProficencyLevel proficiency = parseProficiency(fields.getOrDefault("CustomProf" + i, ""));
            Ability governingAbility;
            if (parsedAbility != null) {
                governingAbility = parsedAbility;
            } else {
                // No natural default exists for a custom skill (unlike a
                // standard skill, which always has SkillDefinition.mainAbility
                // to fall back to) -- Strength is as good a last resort as
                // any, and manualReview flags it for a human to fix.
                governingAbility = Ability.STR;
                flagManualReview(character, "Could not determine a governing ability for custom skill \""
                        + name + "\" (no \"(ABBR)\" suffix); defaulted to STR.");
            }
            skills.add(newSkill(character, definition, governingAbility, proficiency));
        }
        return skills;
    }

    private Ability inferGoverningAbility(Character character, Integer flatModifier, ProficencyLevel proficiency,
                                           Ability fallback, String skillDisplayName) {
        if (flatModifier == null) {
            return fallback;
        }
        int proficiencyBonus = character.getProficiencyBonus() == null ? 0 : character.getProficiencyBonus();
        int impliedModifier = flatModifier - CharacterMath.proficiencyScaledBonus(proficiency, proficiencyBonus);

        List<Ability> matches = abilityModifiers(character).entrySet().stream()
                .filter(e -> e.getValue() == impliedModifier)
                .map(Map.Entry::getKey)
                .toList();

        if (matches.size() == 1) {
            return matches.get(0);
        }
        if (matches.contains(fallback)) {
            // The default explains the number just as well as any other
            // tied candidate. Most ordinary characters have two abilities
            // sharing a modifier (e.g. a Fighter with STR 16/CON 16) --
            // flagging every one of those for review would make the flag
            // meaningless. Only a tie that excludes the default is a
            // genuine signal worth a human's attention.
            return fallback;
        }
        flagManualReview(character, "Could not uniquely determine governing ability for "
                + skillDisplayName + " from import data; defaulted to " + fallback + ".");
        return fallback;
    }

    private Map<Ability, Integer> abilityModifiers(Character character) {
        Map<Ability, Integer> modifiers = new EnumMap<>(Ability.class);
        putIfPresent(modifiers, Ability.STR, character.getStrength());
        putIfPresent(modifiers, Ability.DEX, character.getDexterity());
        putIfPresent(modifiers, Ability.CON, character.getConstitution());
        putIfPresent(modifiers, Ability.INT, character.getIntelligence());
        putIfPresent(modifiers, Ability.WIS, character.getWisdom());
        putIfPresent(modifiers, Ability.CHA, character.getCharisma());
        return modifiers;
    }

    private void putIfPresent(Map<Ability, Integer> modifiers, Ability ability, Integer score) {
        if (score != null) {
            modifiers.put(ability, CharacterMath.abilityModifier(score));
        }
    }

    private void flagManualReview(Character character, String reason) {
        character.setManualReview(true);
        String existing = character.getManualReviewReason();
        character.setManualReviewReason(existing == null || existing.isBlank() ? reason : existing + "; " + reason);
    }

    private CharacterSkill newSkill(Character character, SkillDefinition definition, Ability governingAbility, ProficencyLevel proficiency) {
        CharacterSkill skill = new CharacterSkill();
        skill.setCharacter(character);
        skill.setSkillDefinition(definition);
        skill.setGoverningAbility(governingAbility);
        skill.setProficiency(proficiency);
        skill.setDisadvantage(false);
        return skill;
    }

    private ProficencyLevel parseProficiency(String value) {
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return ProficencyLevel.NONE;
        }
        return switch (trimmed.toUpperCase()) {
            case "H" -> ProficencyLevel.HALF;
            case "P" -> ProficencyLevel.FULL;
            case "E" -> ProficencyLevel.EXPERTISE;
            default -> ProficencyLevel.NONE;
        };
    }

    private Ability parseAbility(String abbreviation) {
        try {
            return Ability.valueOf(abbreviation.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
