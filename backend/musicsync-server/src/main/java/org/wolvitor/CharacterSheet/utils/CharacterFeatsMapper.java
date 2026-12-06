package org.wolvitor.CharacterSheet.utils;

import org.wolvitor.CharacterSheet.derived.ActiveFeatureResolver;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterFeatPick;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.services.FeatFeatures;
import org.wolvitor.dtos.CharacterSheet.CharacterFeatDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterFeatPickDTO;
import org.wolvitor.enums.ArmorProficiency;
import org.wolvitor.enums.FeatPickValueType;
import org.wolvitor.enums.Language;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.ToolProficiency;
import org.wolvitor.enums.WeaponProficiency;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

// Feats D18, A9: the character's feats for the payload, read-only. Option
// and Selection names come from the loaded feat tree by id, so the LAZY pick
// references are never initialised. This mapper applies nothing to the sheet;
// score-increase picks are applied by SheetCalculator (character creation B2a D2).
public final class CharacterFeatsMapper {

    private CharacterFeatsMapper() {
    }

    // B2b P8: `rows` are the active rows (CharacterChoices.activeFeats).
    public static List<CharacterFeatDTO> toDtos(List<CharacterFeat> rows) {
        if (rows == null) {
            return List.of();
        }
        return rows.stream().map(CharacterFeatsMapper::toDto).toList();
    }

    private static CharacterFeatDTO toDto(CharacterFeat row) {
        Feat feat = row.getFeat();
        return new CharacterFeatDTO(row.getId(), row.getFeatName(), feat == null ? null : feat.getId(),
                feat == null ? null : feat.getName(), feat != null, picksInTreeOrder(row));
    }

    // Every active Selection (D11) in tree order: its stored picks in pick
    // order, then one MISSING row per missing pick (A9).
    private static List<CharacterFeatPickDTO> picksInTreeOrder(CharacterFeat row) {
        List<CharacterFeatPickDTO> result = new ArrayList<>();
        Map<Long, List<CharacterFeatPick>> bySelection = row.getPicks().stream()
                .sorted(Comparator.comparing(CharacterFeatPick::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .collect(Collectors.groupingBy(pick -> pick.getSelectionFeature().getId()));
        for (Feature selection : FeatFeatures.activeSelections(row)) {
            List<CharacterFeatPick> picks = bySelection.getOrDefault(selection.getId(), List.of());
            Map<Long, Feature> options = selection.getOptions().stream()
                    .collect(Collectors.toMap(Feature::getId, Function.identity()));
            for (CharacterFeatPick pick : picks) {
                result.add(toDto(selection, pick, options));
            }
            for (int i = picks.size(); i < FeatFeatures.picksNeeded(selection); i++) {
                result.add(new CharacterFeatPickDTO(selection.getId(), selection.getName(), null,
                        FeatPickValueType.MISSING));
            }
        }
        return result;
    }

    private static CharacterFeatPickDTO toDto(Feature selection, CharacterFeatPick pick, Map<Long, Feature> options) {
        if (pick.getOptionFeature() != null) {
            Feature option = options.get(pick.getOptionFeature().getId());
            return new CharacterFeatPickDTO(selection.getId(), selection.getName(),
                    option == null ? null : option.getName(), FeatPickValueType.OPTION);
        }
        if (pick.getAbility() != null) {
            return new CharacterFeatPickDTO(selection.getId(), selection.getName(), pick.getAbility().name(),
                    FeatPickValueType.ABILITY);
        }
        // B2b F7: a proficiency pick shows the skill's name or the constant's label.
        if (pick.getSkillDefinition() != null) {
            return new CharacterFeatPickDTO(selection.getId(), selection.getName(),
                    pick.getSkillDefinition().getName(), FeatPickValueType.PROFICIENCY);
        }
        if (pick.getProficiencyValue() != null) {
            return new CharacterFeatPickDTO(selection.getId(), selection.getName(),
                    proficiencyLabel(selection, pick.getProficiencyValue()), FeatPickValueType.PROFICIENCY);
        }
        return new CharacterFeatPickDTO(selection.getId(), selection.getName(), pick.getSpell().getName(),
                FeatPickValueType.SPELL);
    }

    // The display name ProficiencyLabelService serves for the constant; the
    // constant's name when it is none of the Selection's categories'.
    private static String proficiencyLabel(Feature selection, String value) {
        ProficiencyCategory category = ActiveFeatureResolver.valueCategory(selection, value);
        if (category == null) {
            return value;
        }
        return switch (category) {
            case ARMOR -> ArmorProficiency.valueOf(value).getDisplayName();
            case WEAPON -> WeaponProficiency.valueOf(value).getDisplayName();
            case TOOL -> ToolProficiency.valueOf(value).getDisplayName();
            case LANGUAGE -> Language.valueOf(value).getDisplayName();
            case SKILL -> value; // skills are ids, never values
        };
    }
}
