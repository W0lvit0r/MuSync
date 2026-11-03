package org.wolvitor.CharacterSheet.services;

import org.wolvitor.CharacterSheet.derived.ActiveFeatureResolver;
import org.wolvitor.CharacterSheet.derived.CharacterChoices;
import org.wolvitor.CharacterSheet.derived.PassiveEffects;
import org.wolvitor.CharacterSheet.derived.PickIndex;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.Classes.entities.Background;
import org.wolvitor.Classes.entities.BackgroundEquipment;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.ProficiencyEffect;
import org.wolvitor.Classes.services.FeatFeatures;
import org.wolvitor.Classes.services.FeatPrerequisites;
import org.wolvitor.Classes.services.FeatureTreeOperations;
import org.wolvitor.dtos.CharacterSheet.BackgroundDraftDTO;
import org.wolvitor.dtos.CharacterSheet.BackgroundReplacementDTO;
import org.wolvitor.dtos.CharacterSheet.DraftFieldErrorDTO;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

// Part C2: the background rules of a draft, pure over the catalogue trees. A
// duplicate (P5) is a skill or tool a fixed grant of the background shares with
// another app source: class, subclass, species, feats, or picks of those. Stored
// PDF proficiencies and the background's own choice picks never count (W1). The
// messages are mirrored verbatim by the frontend.
final class BackgroundDraftRules {

    static final String TAB = "BACKGROUND";
    static final String UNKNOWN_BACKGROUND = "Unknown background.";
    private static final String NOT_A_DUPLICATE = "This proficiency isn't a duplicate.";
    private static final String ALREADY_HELD = "You already have this proficiency.";
    private static final String NOT_ALLOWED_ITEM = "Not an allowed item.";

    // Skills and tools an app source grants.
    record Held(Set<Long> skills, Set<String> tools) {
        static final Held NONE = new Held(Set.of(), Set.of());

        static Held empty() {
            return new Held(new HashSet<>(), new HashSet<>());
        }

        void add(Held other) {
            skills.addAll(other.skills);
            tools.addAll(other.tools);
        }
    }

    record Duplicates(Set<Long> skills, Set<String> tools) {
    }

    private BackgroundDraftRules() {
    }

    // The stored feat rows' grants and picks; only their active rows are passed.
    static Held storedFeats(List<CharacterFeat> activeRows) {
        Held held = Held.empty();
        for (CharacterFeat row : activeRows) {
            FeatFeatures.grantedFeatures(row).forEach(feature -> addFixed(feature, true, held));
        }
        for (PassiveEffects.Grant grant : ActiveFeatureResolver.featPickGrants(activeRows)) {
            if (grant.category() == ProficiencyCategory.SKILL) {
                if (grant.skill() != null && CharacterChoices.grantsSkillProficiency(grant.source().feature())
                        && counts(grant.level())) {
                    held.skills().add(grant.skill().getId());
                }
            } else if (grant.category() == ProficiencyCategory.TOOL) {
                held.tools().add(grant.value());
            }
        }
        return held;
    }

    // One catalogue feat of a draft with the entry's own picks. No level gate (feats D5).
    static Held draftFeat(Feat feat, PickIndex own) {
        Held held = Held.empty();
        CharacterChoices.Source source = new CharacterChoices.Source(CharacterChoices.Owner.SPECIES, feat.getName(),
                feat.getFeatures(), Integer.MAX_VALUE, false);
        ActiveFeatureResolver.activeFeatures(source, own).forEach(feature -> addFixed(feature, true, held));
        FeatFeatures.draftSelections(feat, own)
                .forEach(selection -> addPicks(selection, FeatFeatures.picksNeeded(selection), own, held));
        return held;
    }

    // What the other sources and the feats hold. A background source among the
    // sources is passed over: its own picks never count.
    private static Held held(List<CharacterChoices.Source> sources, PickIndex picks, Held feats) {
        Held held = Held.empty();
        held.add(feats);
        List<CharacterChoices.Source> others = sources.stream()
                .filter(source -> source.owner() != CharacterChoices.Owner.BACKGROUND).toList();
        for (CharacterChoices.Source source : others) {
            ActiveFeatureResolver.activeFeatures(source, picks)
                    .forEach(feature -> addFixed(feature, source.firstClass(), held));
        }
        for (CharacterChoices.OpenChoice choice : CharacterChoices.open(others, picks)) {
            addPicks(choice.selection(), choice.allowed(), picks, held);
        }
        return held;
    }

    // The fixed grants of the background's parts: never a choice or its options.
    private static Held fixed(Background background) {
        Held held = Held.empty();
        if (background.getFeatures() != null) {
            background.getFeatures().stream()
                    .filter(feature -> feature.getKind() == FeatureKind.GRANTED)
                    .forEach(feature -> addFixed(feature, false, held));
        }
        return held;
    }

    private static void addFixed(Feature feature, boolean firstClass, Held held) {
        if (feature.getPassives() == null) {
            return;
        }
        for (Passive passive : feature.getPassives()) {
            if (passive.getProficiencyEffects() == null) {
                continue;
            }
            for (ProficiencyEffect effect : passive.getProficiencyEffects()) {
                if (effect.isFirstClassOnly() && !firstClass) {
                    continue;
                }
                if (effect.getCategory() == ProficiencyCategory.SKILL) {
                    if (effect.getSkillDefinition() != null && counts(effect.getLevel())) {
                        held.skills().add(effect.getSkillDefinition().getId());
                    }
                } else if (effect.getCategory() == ProficiencyCategory.TOOL && effect.getValue() != null) {
                    held.tools().add(effect.getValue());
                }
            }
        }
    }

    private static void addPicks(Feature selection, int allowed, PickIndex picks, Held held) {
        if (FeatureTreeOperations.currentType(selection) != SelectionType.PROFICIENCY) {
            return;
        }
        // An Expertise choice that requires proficiency grants none itself.
        if (CharacterChoices.grantsSkillProficiency(selection) && counts(selection.getProficiencyLevel())) {
            picks.skillIds(selection.getId()).stream().filter(Objects::nonNull).distinct().limit(allowed)
                    .forEach(held.skills()::add);
        }
        picks.values(selection.getId()).stream().distinct().limit(allowed)
                .filter(value -> ActiveFeatureResolver.valueCategory(selection, value) == ProficiencyCategory.TOOL)
                .forEach(held.tools()::add);
    }

    // P5: FULL or EXPERTISE; an unset level is FULL (as addPickGrants).
    private static boolean counts(ProficencyLevel level) {
        return level == null || level == ProficencyLevel.FULL || level == ProficencyLevel.EXPERTISE;
    }

    // sources: without the background (one among them is passed over). feats:
    // the draft's or the stored ones (storedFeats, draftFeat).
    static Duplicates duplicates(List<CharacterChoices.Source> sources, PickIndex picks, Held feats,
                                 Background background) {
        return duplicates(held(sources, picks, feats), fixed(background));
    }

    private static Duplicates duplicates(Held others, Held fixed) {
        Set<Long> skills = new HashSet<>(fixed.skills());
        skills.retainAll(others.skills());
        Set<String> tools = new HashSet<>(fixed.tools());
        tools.retainAll(others.tools());
        return new Duplicates(skills, tools);
    }

    // One error per replacement, the first failing rule. A duplicate gives one
    // replacement, so naming it again is no duplicate any more. standardSkills:
    // what a replacement may be (the replaced skill may also be a non-standard
    // skill the background grants).
    static List<DraftFieldErrorDTO> problems(BackgroundDraftDTO draft, Background background,
                                             List<CharacterChoices.Source> sources, PickIndex picks, Held feats,
                                             Set<Long> standardSkills) {
        Held others = held(sources, picks, feats);
        Held fixed = fixed(background);
        Duplicates duplicates = duplicates(others, fixed);
        Held taken = Held.empty();
        taken.add(others);
        taken.add(fixed);
        Set<Long> openSkills = new HashSet<>(duplicates.skills());
        Set<String> openTools = new HashSet<>(duplicates.tools());

        List<DraftFieldErrorDTO> errors = new ArrayList<>();
        List<BackgroundReplacementDTO> rows = replacements(draft);
        for (int i = 0; i < rows.size(); i++) {
            BackgroundReplacementDTO row = rows.get(i);
            String message;
            if (isSkillRow(row)) {
                boolean known = standardSkills.contains(row.getReplacementSkillId())
                        && (standardSkills.contains(row.getReplacedSkillId())
                                || duplicates.skills().contains(row.getReplacedSkillId()));
                message = !known ? PickRules.UNKNOWN_PROFICIENCY
                        : !openSkills.remove(row.getReplacedSkillId()) ? NOT_A_DUPLICATE
                        : !taken.skills().add(row.getReplacementSkillId()) ? ALREADY_HELD : null;
            } else if (isToolRow(row)) {
                boolean known = FeatPrerequisites.isProficiency(ProficiencyCategory.TOOL, row.getReplacedTool())
                        && FeatPrerequisites.isProficiency(ProficiencyCategory.TOOL, row.getReplacementTool());
                message = !known ? PickRules.UNKNOWN_PROFICIENCY
                        : !openTools.remove(row.getReplacedTool()) ? NOT_A_DUPLICATE
                        : !taken.tools().add(row.getReplacementTool()) ? ALREADY_HELD : null;
            } else {
                message = PickRules.UNKNOWN_PROFICIENCY;
            }
            if (message != null) {
                errors.add(new DraftFieldErrorDTO(TAB, "background.replacements[" + i + "]", message));
            }
        }
        return errors;
    }

    private static boolean isSkillRow(BackgroundReplacementDTO row) {
        return row != null && row.getReplacedSkillId() != null && row.getReplacementSkillId() != null
                && row.getReplacedTool() == null && row.getReplacementTool() == null;
    }

    private static boolean isToolRow(BackgroundReplacementDTO row) {
        return row != null && row.getReplacedTool() != null && row.getReplacementTool() != null
                && row.getReplacedSkillId() == null && row.getReplacementSkillId() == null;
    }

    static List<BackgroundReplacementDTO> replacements(BackgroundDraftDTO draft) {
        return draft.getReplacements() == null ? List.of() : draft.getReplacements();
    }

    // P3: one entry per row, in row order; null = none chosen, which never blocks.
    static List<DraftFieldErrorDTO> equipmentProblems(BackgroundDraftDTO draft, Background background) {
        List<BackgroundEquipment> rows = background.getEquipment();
        List<Long> itemIds = draft.getEquipmentItemIds() == null ? List.of() : draft.getEquipmentItemIds();
        if (itemIds.size() != rows.size()) {
            return List.of(new DraftFieldErrorDTO(TAB, "background.equipment", NOT_ALLOWED_ITEM));
        }
        List<DraftFieldErrorDTO> errors = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            Long itemId = itemIds.get(i);
            if (itemId != null && rows.get(i).getItems().stream().noneMatch(item -> itemId.equals(item.getId()))) {
                errors.add(new DraftFieldErrorDTO(TAB, "background.equipment[" + i + "]", NOT_ALLOWED_ITEM));
            }
        }
        return errors;
    }
}
