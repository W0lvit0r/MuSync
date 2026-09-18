package org.wolvitor.CharacterSheet.pdfimport;

import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.SpellClass;
import org.wolvitor.CharacterSheet.repos.ClassDefinitionRepository;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.enums.Ability;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class ClassSpellcastingImporter {

    private static final Pattern NAME_AND_LEVEL = Pattern.compile("^(.*\\S)\\s+(\\d+)$");

    // Class.name is @Column(length = 120), matching Action/Feature -- but
    // unlike those, this value comes straight from an unbounded external PDF
    // form field with no length bound in the regex above. Truncate here so a
    // pathological PDF degrades gracefully (a clipped name, still linkable
    // and flaggable) instead of raising a DataException on flush and
    // aborting the whole import.
    private static final int NAME_MAX_LENGTH = 120;

    private final ClassDefinitionRepository classDefinitionRepository;
    private final CharacterClassRepository characterClassRepository;

    public ClassSpellcastingImporter(ClassDefinitionRepository classDefinitionRepository,
                                      CharacterClassRepository characterClassRepository) {
        this.classDefinitionRepository = classDefinitionRepository;
        this.characterClassRepository = characterClassRepository;
    }

    public List<Class> importClasses(Map<String, String> fields, Character character) {
        List<Class> classes = new ArrayList<>();
        // Case-insensitive lookup from the *parsed* class name (not the
        // resolved ClassDefinition's name, which may be absent for an
        // unmatched homebrew class) to its Class entry -- this is what
        // ties a spellcasting header token back to the right entry.
        Map<String, Class> classesByParsedName = new LinkedHashMap<>();

        String classLevel = fields.getOrDefault("CLASS  LEVEL", "");
        if (classLevel.isBlank()) {
            return classes;
        }
        for (String segment : classLevel.split(" / ")) {
            Matcher matcher = NAME_AND_LEVEL.matcher(segment.trim());
            if (!matcher.matches()) {
                continue;
            }
            String name = matcher.group(1).trim();
            if (name.length() > NAME_MAX_LENGTH) {
                name = name.substring(0, NAME_MAX_LENGTH);
            }
            // Regex-guarded to digits-only, but an absurdly long digit
            // string can still overflow int -- Class.level is a nullable
            // Integer, so an unparseable level just ends up null instead
            // of crashing the whole import.
            Integer level = PdfValueParsing.parseSignedInt(matcher.group(2));
            Class characterClass = new Class();
            characterClass.setCharacter(character);
            characterClass.setLevel(level);
            // Kept whether or not a ClassDefinition or campaign class below
            // ends up matching -- an unrecognised homebrew class still has
            // a name worth keeping (Task 4 surfaces it).
            characterClass.setName(name);
            classDefinitionRepository.findByNameIgnoreCase(name).ifPresent(characterClass::setClassDefinition);
            linkCampaignClass(character, name, characterClass);
            classes.add(characterClass);
            classesByParsedName.put(name.toUpperCase(), characterClass);
        }

        applySpellcasting(fields, classesByParsedName, character);
        return classes;
    }

    // Resolves the campaign's homebrew class (if any) that owns this parsed
    // class name, so a later read can reach its Features. Uses
    // character.getCampaignId() -- set by CharacterImportService on this
    // same Character before importClasses runs, the same way
    // InventoryImportService reads it rather than taking it as a separate
    // parameter. No match is the normal case (most campaigns have no
    // homebrew class by that name yet, or none at all) and is never an
    // import failure.
    private void linkCampaignClass(Character character, String name, Class characterClass) {
        List<CharacterClass> matches = characterClassRepository.findByCampaignIdAndNameIgnoreCase(character.getCampaignId(), name);
        if (matches.size() == 1) {
            characterClass.setCampaignClass(matches.get(0));
        } else if (matches.size() > 1) {
            // Not reachable through a single API call -- ClassManagementService
            // rejects a duplicate class name per campaign with 409 on both
            // create and rename. But existsByCampaignIdAndNameIgnoreCase
            // followed by save is check-then-act with no transaction and no
            // unique constraint backing it, so two concurrent creates can
            // both pass the check and both insert. This guard is therefore
            // genuinely load-bearing against that race, not just legacy or
            // hand-inserted rows. Link neither and flag for manual review,
            // matching this class's existing manual-review pattern below.
            ManualReviewNotes.flag(character, matches.size() + " campaign classes are named '" + name + "'; linked neither.");
        }
    }

    private void applySpellcasting(Map<String, String> fields, Map<String, Class> classesByParsedName, Character character) {
        List<String> classTokens = splitOrEmpty(fields.getOrDefault("spellCastingClass0", ""));
        List<String> abilityTokens = splitOrEmpty(fields.getOrDefault("spellCastingAbility0", ""));
        List<String> dcTokens = splitOrEmpty(fields.getOrDefault("spellSaveDC0", ""));
        List<String> bonusTokens = splitOrEmpty(fields.getOrDefault("spellAtkBonus0", ""));

        int size = classTokens.size();
        if (abilityTokens.size() != size || dcTokens.size() != size || bonusTokens.size() != size) {
            character.setManualReview(true);
            character.setManualReviewReason(
                    "Spellcasting header fields have mismatched token counts: "
                            + "spellCastingClass0=" + classTokens.size()
                            + ", spellCastingAbility0=" + abilityTokens.size()
                            + ", spellSaveDC0=" + dcTokens.size()
                            + ", spellAtkBonus0=" + bonusTokens.size());
            return;
        }

        for (int i = 0; i < size; i++) {
            Class matchingClass = classesByParsedName.get(classTokens.get(i).toUpperCase());
            if (matchingClass == null) {
                continue;
            }
            SpellClass spellClass = new SpellClass();
            spellClass.setCharacterClass(matchingClass);
            spellClass.setName(classTokens.get(i));
            spellClass.setSpellcastingAbility(parseAbility(abilityTokens.get(i)));
            spellClass.setSpellSaveDC(PdfValueParsing.parseSignedInt(dcTokens.get(i)));
            spellClass.setSpellAttackBonus(PdfValueParsing.parseSignedInt(bonusTokens.get(i)));
            matchingClass.getSpellcasting().add(spellClass);
        }
    }

    private List<String> splitOrEmpty(String raw) {
        if (raw.isBlank()) {
            return List.of();
        }
        List<String> tokens = new ArrayList<>();
        for (String token : raw.split(" / ")) {
            tokens.add(token.trim());
        }
        return tokens;
    }

    private Ability parseAbility(String abbreviation) {
        try {
            return Ability.valueOf(abbreviation.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
