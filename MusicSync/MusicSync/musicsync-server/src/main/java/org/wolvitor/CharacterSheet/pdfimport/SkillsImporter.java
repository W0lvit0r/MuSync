package org.wolvitor.CharacterSheet.pdfimport;

import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.CharacterSheet.repos.SkillDefinitionRepository;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.CharacterSheetView;
import org.wolvitor.enums.ProficencyLevel;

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
            Integer modifier = PdfValueParsing.parseSignedInt(fields.getOrDefault(standardSkill.modifierField(), ""));
            ProficencyLevel proficiency = parseProficiency(fields.getOrDefault(standardSkill.profField(), ""));
            skills.add(newSkill(character, definition, modifier, proficiency));
        }
        for (int i = 1; i <= 3; i++) {
            String rawName = fields.getOrDefault("CustomSkill" + i, "");
            if (rawName.isBlank()) {
                continue;
            }
            Matcher matcher = CUSTOM_SKILL_NAME.matcher(rawName.trim());
            String name = matcher.matches() ? matcher.group(1).trim() : rawName.trim();
            Ability mainAbility = matcher.matches() ? parseAbility(matcher.group(2)) : null;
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
                            new SkillDefinition(null, name, mainAbility, Set.<CharacterSheetView>of())));
            Integer modifier = PdfValueParsing.parseSignedInt(fields.getOrDefault("Custom Skill Bonus " + i, ""));
            ProficencyLevel proficiency = parseProficiency(fields.getOrDefault("CustomProf" + i, ""));
            skills.add(newSkill(character, definition, modifier, proficiency));
        }
        return skills;
    }

    private CharacterSkill newSkill(Character character, SkillDefinition definition, Integer modifier, ProficencyLevel proficiency) {
        CharacterSkill skill = new CharacterSkill();
        skill.setCharacter(character);
        skill.setSkillDefinition(definition);
        skill.setModifier(modifier);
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
