package org.wolvitor.CharacterSheet.pdfimport;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterFeatPick;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.services.FeatCatalog;
import org.wolvitor.Classes.services.FeatFeatures;
import org.wolvitor.Classes.services.FeatPickRules;
import org.wolvitor.Classes.services.FeatPrerequisites;
import org.wolvitor.Classes.services.FeatureTreeOperations;
import org.wolvitor.Classes.utils.ClassNames;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.FeatureKind;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// Feats D10-D17: links the FEATS block's feats, fills the picks it can read
// and notes what it couldn't. Runs after abilities, species, proficiencies,
// classes and spellcasting (D16), because the picks and prerequisites read
// them. Never refuses a feat (D15).
@Component
@RequiredArgsConstructor
public class FeatImporter {

    private static final int NAME_MAX_LENGTH = 120;

    private final FeatCatalog catalog;
    private final FeatPickRules pickRules;

    public void apply(Map<String, String> fields, Character character) {
        // D17, A2: replace, never add to, earlier rows.
        character.getFeats().clear();
        List<FeatsBlockParser.ParsedFeat> parsed = FeatsBlockParser.parse(SubclassLineParser.featuresText(fields));
        Map<Long, Integer> timesListed = new HashMap<>();
        int position = 0;
        for (FeatsBlockParser.ParsedFeat entry : parsed) {
            String name = entry.name().length() > NAME_MAX_LENGTH
                    ? entry.name().substring(0, NAME_MAX_LENGTH) : entry.name();
            CharacterFeat row = new CharacterFeat(null, character, name, null, position++);
            character.getFeats().add(row);
            Optional<Feat> match = catalog.findVisibleByName(character.getCampaignId(), entry.name());
            if (match.isEmpty()) {
                ManualReviewNotes.flag(character, "Feat '" + name + "' not found");
                continue;
            }
            Feat feat = match.get();
            row.setFeat(feat);
            // D13: every row is kept; each extra one of a non-repeatable feat is noted.
            if (timesListed.merge(feat.getId(), 1, Integer::sum) > 1 && !feat.isRepeatable()) {
                ManualReviewNotes.flag(character,
                        "Feat '" + feat.getName() + "' is not repeatable but is listed more than once");
            }
            fillPicks(character, row, entry.pickLines());
        }
        // D15: after every link and pick, so a FEAT prerequisite sees the whole list.
        for (CharacterFeat row : character.getFeats()) {
            if (row.getFeat() == null) {
                continue;
            }
            for (String unmet : FeatPrerequisites.unmet(character, row)) {
                ManualReviewNotes.flag(character,
                        "Feat '" + row.getFeat().getName() + "': prerequisite not met: " + unmet);
            }
        }
    }

    // D14, A12: two passes -- the feat's own Selections, then the Selections
    // under the options picked in the first pass (D6 allows no deeper).
    private void fillPicks(Character character, CharacterFeat row, List<String> lines) {
        Set<Integer> spent = new HashSet<>();
        List<Feature> level = row.getFeat().getFeatures().stream()
                .filter(part -> part.getKind() == FeatureKind.CHOICE)
                .toList();
        while (!level.isEmpty()) {
            fillLevel(character, row, level, lines, spent);
            level = nestedUnderPickedOptions(row, level);
        }
    }

    private void fillLevel(Character character, CharacterFeat row, List<Feature> level, List<String> lines,
                           Set<Integer> spent) {
        List<Feature> matchable = new ArrayList<>();
        for (Feature selection : level) {
            if (FeatFeatures.isSpellcastingSelection(selection)) {
                pickSpellcastingAbility(character, row, selection);
            } else {
                matchable.add(selection);
            }
        }
        // Which of this pass's Selections each unused line names. A line
        // that names two is never used (D14).
        Map<Integer, Feature> owner = new LinkedHashMap<>();
        for (int i = 0; i < lines.size(); i++) {
            if (spent.contains(i)) {
                continue;
            }
            String line = lines.get(i);
            List<Feature> matching = matchable.stream().filter(s -> matches(character, s, line)).toList();
            if (matching.size() > 1) {
                spent.add(i);
            } else if (matching.size() == 1) {
                owner.put(i, matching.get(0));
            }
        }
        for (Feature selection : matchable) {
            for (Map.Entry<Integer, Feature> entry : owner.entrySet()) {
                if (picksFor(row, selection).size() >= FeatFeatures.picksNeeded(selection)) {
                    break;
                }
                if (entry.getValue() != selection || spent.contains(entry.getKey())) {
                    continue;
                }
                spent.add(entry.getKey());
                store(character, row, selection, lines.get(entry.getKey()));
            }
        }
        for (Feature selection : level) {
            int missing = FeatFeatures.picksNeeded(selection) - picksFor(row, selection).size();
            if (missing > 0) {
                ManualReviewNotes.flag(character, "Feat '" + row.getFeat().getName() + "': " + missing
                        + " pick(s) missing for '" + selection.getName() + "'");
            }
        }
    }

    private List<Feature> nestedUnderPickedOptions(CharacterFeat row, List<Feature> level) {
        Set<Long> picked = FeatFeatures.pickedOptionIds(row);
        List<Feature> nested = new ArrayList<>();
        for (Feature selection : level) {
            for (Feature option : selection.getOptions()) {
                if (option.getKind() == FeatureKind.OPTION && picked.contains(option.getId())) {
                    option.getOptions().stream()
                            .filter(child -> child.getKind() == FeatureKind.CHOICE)
                            .forEach(nested::add);
                }
            }
        }
        return nested;
    }

    // D14: what a line can name in a Selection.
    private boolean matches(Character character, Feature selection, String line) {
        return switch (FeatureTreeOperations.currentType(selection)) {
            case OPTIONS -> option(selection, line).isPresent();
            case ABILITY -> FeatPickRules.parseAbility(line).isPresent();
            case SPELLS -> pickRules.findSpell(character.getCampaignId(), line, selection).isPresent();
            case PROFICIENCY, FEAT -> false; // Not yet supported in PDF import (Character Creation epic)
        };
    }

    // D11, D14: a matched value the Selection doesn't allow, or a repeated
    // option or spell, is not stored; its line is used up either way.
    private void store(Character character, CharacterFeat row, Feature selection, String line) {
        List<CharacterFeatPick> existing = picksFor(row, selection);
        switch (FeatureTreeOperations.currentType(selection)) {
            case OPTIONS -> {
                Feature option = option(selection, line).orElseThrow();
                if (existing.stream().noneMatch(pick -> pick.getOptionFeature() == option)) {
                    row.getPicks().add(CharacterFeatPick.option(row, selection, option));
                }
            }
            case ABILITY -> {
                Ability ability = FeatPickRules.parseAbility(line).orElseThrow();
                List<Ability> picked = existing.stream().map(CharacterFeatPick::getAbility).toList();
                if (FeatPickRules.abilityAllowed(selection, picked, ability)) {
                    row.getPicks().add(CharacterFeatPick.ability(row, selection, ability));
                }
            }
            case SPELLS -> {
                Spell spell = pickRules.findSpell(character.getCampaignId(), line, selection).orElseThrow();
                if (existing.stream().noneMatch(pick -> pick.getSpell() == spell)) {
                    row.getPicks().add(CharacterFeatPick.spell(row, selection, spell));
                }
            }
            case PROFICIENCY, FEAT -> {
                // Not yet supported in PDF import (Character Creation epic)
            }
        }
    }

    // D14, A12: the allowed ability with the highest stored score, in enum
    // order for a stable tie message. Even a lone allowed ability needs a
    // score: without one the pick stays empty and is noted.
    private void pickSpellcastingAbility(Character character, CharacterFeat row, Feature selection) {
        List<Ability> candidates = Arrays.stream(Ability.values())
                .filter(selection.getSelectionAbilities()::contains)
                .toList();
        if (candidates.isEmpty()) {
            return;
        }
        Integer best = candidates.stream()
                .map(ability -> FeatPrerequisites.abilityScore(character, ability))
                .filter(Objects::nonNull)
                .max(Integer::compare)
                .orElse(null);
        String feat = row.getFeat().getName();
        if (best == null) {
            ManualReviewNotes.flag(character, "Feat '" + feat + "': spellcasting ability can't be chosen for '"
                    + selection.getName() + "': no ability scores");
            return;
        }
        List<Ability> top = candidates.stream()
                .filter(ability -> best.equals(FeatPrerequisites.abilityScore(character, ability)))
                .toList();
        if (top.size() > 1) {
            ManualReviewNotes.flag(character, "Feat '" + feat + "': spellcasting ability tie between "
                    + top.stream().map(Enum::name).collect(Collectors.joining(", "))
                    + " for '" + selection.getName() + "'");
            return;
        }
        row.getPicks().add(CharacterFeatPick.ability(row, selection, top.get(0)));
    }

    private static Optional<Feature> option(Feature selection, String line) {
        String wanted = ClassNames.normalize(line);
        return selection.getOptions().stream()
                .filter(option -> option.getKind() == FeatureKind.OPTION)
                .filter(option -> ClassNames.normalize(option.getName()).equals(wanted))
                .findFirst();
    }

    private static List<CharacterFeatPick> picksFor(CharacterFeat row, Feature selection) {
        return row.getPicks().stream().filter(pick -> pick.getSelectionFeature() == selection).toList();
    }
}
