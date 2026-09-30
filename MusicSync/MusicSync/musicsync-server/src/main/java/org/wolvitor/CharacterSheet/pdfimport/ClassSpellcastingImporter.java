package org.wolvitor.CharacterSheet.pdfimport;

import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.entities.SpellClass;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.services.SubclassCatalog;
import org.wolvitor.Classes.utils.ClassNames;
import org.wolvitor.enums.Ability;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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

    private final CharacterClassRepository characterClassRepository;
    private final SubclassCatalog subclassCatalog;

    public ClassSpellcastingImporter(CharacterClassRepository characterClassRepository, SubclassCatalog subclassCatalog) {
        this.characterClassRepository = characterClassRepository;
        this.subclassCatalog = subclassCatalog;
    }

    public List<Class> importClasses(Map<String, String> fields, Character character) {
        List<Class> classes = new ArrayList<>();
        // Case-insensitive lookup from the *parsed* class name (not the
        // linked class's name, which differs for a replacing homebrew class
        // and is absent for an unmatched one) to its Class entry -- this is what
        // ties a spellcasting header token back to the right entry.
        Map<String, Class> classesByParsedName = new LinkedHashMap<>();

        String classLevel = fields.getOrDefault("CLASS  LEVEL", "");
        if (classLevel.isBlank()) {
            return classes;
        }
        // D16: computed once for the whole PDF and reused for every class
        // entry below -- the FeaturesTraits fields aren't per-class, the
        // block search in SubclassLineParser.find is.
        String featuresText = SubclassLineParser.featuresText(fields);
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
            // Kept whether or not a class below ends up matching -- an
            // unrecognised homebrew class still has a name worth keeping
            // (D4: provenance and later re-resolution).
            characterClass.setName(name);
            linkClass(character, name, characterClass);
            linkSubclass(character, name, characterClass, featuresText);
            classes.add(characterClass);
            classesByParsedName.put(name.toUpperCase(), characterClass);
        }

        applySpellcasting(fields, classesByParsedName, character);
        // D8: the PDF lists the character's first class first.
        if (!classes.isEmpty()) {
            classes.get(0).setFirstClass(true);
        }
        return classes;
    }

    // D8 import resolution, in the character's campaign: a homebrew class
    // with this exact name first (custom classes like "Blood Hunter"), then
    // the global class -- or the campaign's homebrew class that replaces it.
    // Uses character.getCampaignId(), set by CharacterImportService on this
    // same Character before importClasses runs. No match is never an import
    // failure; the entry just stays unlinked. V28's unique indexes make each
    // lookup return at most one row.
    private void linkClass(Character character, String name, Class entry) {
        String normalized = ClassNames.normalize(name);
        Long campaignId = character.getCampaignId();
        if (campaignId != null) {
            Optional<CharacterClass> homebrew = characterClassRepository.findInCampaignByNormalizedName(campaignId, normalized);
            if (homebrew.isPresent()) {
                entry.setLinkedClass(homebrew.get());
                return;
            }
        }
        characterClassRepository.findGlobalByNormalizedName(normalized).ifPresent(global -> entry.setLinkedClass(
                campaignId == null
                        ? global
                        : characterClassRepository.findByCampaignIdAndReplacesClass_Id(campaignId, global.getId()).orElse(global)));
    }

    // D16: the subclass named on the entry's own "| ..." line under its
    // linked class's Subclass Selection feature. A replacing homebrew class
    // without its own selection feature (D9, D15) finds nothing here and
    // adds no note -- selectionFeature is empty for it, same as an
    // unlinked entry.
    private void linkSubclass(Character character, String name, Class entry, String featuresText) {
        CharacterClass linked = entry.getLinkedClass();
        if (linked == null) {
            return;
        }
        Optional<Feature> selection = subclassCatalog.selectionFeature(linked);
        if (selection.isEmpty()) {
            return;
        }
        Optional<String> found = SubclassLineParser.find(featuresText, name, selection.get().getName());
        if (found.isEmpty()) {
            return;
        }
        entry.setSubclassName(found.get());
        subclassCatalog.findByName(linked, character.getCampaignId(), found.get())
                .ifPresentOrElse(
                        effective -> entry.setLinkedSubclass(effective.subclass()),
                        () -> ManualReviewNotes.flag(character,
                                "Subclass '" + found.get() + "' not found for " + linked.getName()));
    }

    private void applySpellcasting(Map<String, String> fields, Map<String, Class> classesByParsedName, Character character) {
        List<String> classTokens = splitOrEmpty(fields.getOrDefault("spellCastingClass0", ""));
        List<String> abilityTokens = splitOrEmpty(fields.getOrDefault("spellCastingAbility0", ""));
        List<String> dcTokens = splitOrEmpty(fields.getOrDefault("spellSaveDC0", ""));
        List<String> bonusTokens = splitOrEmpty(fields.getOrDefault("spellAtkBonus0", ""));

        int size = classTokens.size();
        if (abilityTokens.size() != size || dcTokens.size() != size || bonusTokens.size() != size) {
            ManualReviewNotes.flag(character,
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
