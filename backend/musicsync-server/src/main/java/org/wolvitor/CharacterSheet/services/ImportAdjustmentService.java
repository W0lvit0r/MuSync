package org.wolvitor.CharacterSheet.services;

import org.springframework.stereotype.Service;
import org.wolvitor.CharacterSheet.derived.ActiveFeatureResolver;
import org.wolvitor.CharacterSheet.derived.CharacterChoices;
import org.wolvitor.CharacterSheet.derived.Derived;
import org.wolvitor.CharacterSheet.derived.DerivedEntry;
import org.wolvitor.CharacterSheet.derived.DerivedSheet;
import org.wolvitor.CharacterSheet.derived.ImportedValues;
import org.wolvitor.CharacterSheet.derived.SheetCalculator;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSkill;
import org.wolvitor.CharacterSheet.entities.SenseEntry;
import org.wolvitor.CharacterSheet.entities.SpeedEntry;
import org.wolvitor.Modifications.entities.CharacterValueModification;
import org.wolvitor.Modifications.entities.Modification;
import org.wolvitor.Modifications.entities.SavingThrowModification;
import org.wolvitor.Modifications.entities.SenseModification;
import org.wolvitor.Modifications.entities.SkillModification;
import org.wolvitor.Modifications.entities.SpeedModification;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.ModificationOrigin;
import org.wolvitor.enums.ModificationType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

// Spec D4: an imported character keeps showing the numbers it showed before
// derivation. For every value whose derived number differs from the imported
// one, the difference is stored as one MANUAL BONUS "Imported adjustment"
// row, so the breakdown explains it and later level-ups still move the value.
// B2a D10/D11: the six ability scores are such values too -- the stored
// score is the PDF's final number, so increases from linked features are
// offset. B2b F15: a save a feat makes proficient is re-targeted the same way
// (retargetFeatSaves). Used at import (CharacterImportService) and by the one-time backfill.
@Service
public class ImportAdjustmentService {

    public static final String LABEL = "Imported adjustment";

    private final SheetCalculator sheetCalculator;

    public ImportAdjustmentService(SheetCalculator sheetCalculator) {
        this.sheetCalculator = sheetCalculator;
    }

    // Idempotent: removes earlier LABEL rows, then adds one MANUAL BONUS per
    // value whose derived number differs from the imported one. Re-derives
    // after each group, because later values read earlier ones (the scores
    // feed everything; PB feeds saves and skills; skills feed the passive
    // scores). A score's row follows its own rule: see adjustScores.
    public void apply(Character character, ImportedValues imported) {
        removeEarlierAdjustments(character);

        // B2a D11: scores first -- every later value reads them.
        adjustScores(character, imported.abilityScores(), List.of(Ability.values()));

        DerivedSheet sheet = sheetCalculator.derive(character);
        adjustValue(character, AdjustableValue.PROFICIENCY_BONUS, imported.proficiencyBonus(), sheet.proficiencyBonus());

        sheet = sheetCalculator.derive(character);
        adjustValue(character, AdjustableValue.ARMOR_CLASS, imported.armorClass(), sheet.armorClass());
        adjustValue(character, AdjustableValue.INITIATIVE, imported.initiative(), sheet.initiative());
        adjustValue(character, AdjustableValue.MAX_HP, imported.maxHp(), sheet.maxHp());
        adjustSaves(character, imported, sheet);
        adjustSkills(character, imported, sheet);
        adjustSpeeds(character, imported, sheet);
        adjustSenses(character, imported, sheet);

        sheet = sheetCalculator.derive(character);
        adjustValue(character, AdjustableValue.PASSIVE_PERCEPTION, imported.passivePerception(), sheet.passivePerception());
        adjustValue(character, AdjustableValue.PASSIVE_INSIGHT, imported.passiveInsight(), sheet.passiveInsight());
        adjustValue(character, AdjustableValue.PASSIVE_INVESTIGATION, imported.passiveInvestigation(),
                sheet.passiveInvestigation());
    }

    // D4 after import: linking or unlinking a species, class or subclass
    // changes the character's active features, so the stored deltas must
    // move with it or the sheet stops showing the imported numbers. Callers
    // run this in the same transaction, after the link change. Only an
    // imported character is re-targeted (B2a D10: the flag, not the presence
    // of adjustment rows); a native one is derived and left alone.
    // Returns whether it re-targeted.
    // Task 12: once the snapshot columns are dropped, fromStoredColumns goes
    // away and this must become "derive before the change, re-target to
    // those values after".
    public boolean retargetIfImported(Character character) {
        if (character == null || !character.isImported()) {
            return false;
        }
        apply(character, ImportedValues.fromStoredColumns(character));
        return true;
    }

    // B2a D12 (backfill version 2): score rows only. A score that already has
    // an adjustment row is left alone; no other adjustment is recomputed, so
    // rows the player deleted stay deleted and picks that do not change a
    // score (proficiencies, options) keep their effect. An ability pick would
    // be offset like any other increase, but none exists on the first run:
    // ability picks arrive with the release that runs this.
    public void addScoreAdjustments(Character character) {
        List<Ability> missing = new ArrayList<>();
        for (Ability ability : Ability.values()) {
            if (scoreRow(character, AdjustableValue.ofScore(ability)) == null) {
                missing.add(ability);
            }
        }
        adjustScores(character, ImportedValues.fromStoredColumns(character).abilityScores(), missing);
    }

    // B2b F15 (backfill version 3): a feat now makes a saving throw proficient
    // (Resilient), which the PDF's number did not count. Only the feat's own
    // effect is offset: for each such save that was not proficient without the
    // feat (neither the stored flag nor the first class's saves), the save's
    // "Imported adjustment" row moves by minus the proficiency bonus (created
    // when missing, deleted when it reaches 0). Saves already proficient are
    // left alone, and nothing else is read or changed -- not the player's own
    // rows, not the PDF columns. A native character is never touched.
    // Not idempotent: it runs once, gated by seed_state version 3.
    public void retargetFeatSaves(Character character) {
        if (character == null || !character.isImported()) {
            return;
        }
        Set<Ability> abilities = ActiveFeatureResolver.featSaveProficiencies(CharacterChoices.activeFeats(character));
        abilities.removeIf(ability -> proficientWithoutFeats(character, ability));
        if (abilities.isEmpty()) {
            return;
        }
        Derived pb = sheetCalculator.derive(character).proficiencyBonus();
        if (pb == null || pb.value() == 0) {
            return;
        }
        for (Ability ability : abilities) {
            SavingThrowModification row = character.getSavingThrowModifications().stream()
                    .filter(m -> m.getAbility() == ability && isAdjustment(m)).findFirst().orElse(null);
            if (row == null) {
                row = new SavingThrowModification();
                row.setType(ModificationType.BONUS);
                row.setOrigin(ModificationOrigin.MANUAL);
                row.setLabel(LABEL);
                row.setCharacter(character);
                row.setAbility(ability);
                row.setValue(-pb.value());
                character.getSavingThrowModifications().add(row);
            } else if (row.getValue() - pb.value() == 0) {
                character.getSavingThrowModifications().remove(row);
            } else {
                row.setValue(row.getValue() - pb.value());
            }
        }
    }

    // The stored flag or the first class's saves, as SheetCalculator reads them.
    private static boolean proficientWithoutFeats(Character character, Ability ability) {
        if (ImportedValues.storedSaveFlag(character, ability)) {
            return true;
        }
        if (character.getClasses() == null) {
            return false;
        }
        return character.getClasses().stream().filter(org.wolvitor.CharacterSheet.entities.Class::isFirstClass)
                .findFirst().map(first -> first.getLinkedClass() != null
                        && first.getLinkedClass().getSavingThrowProficiencies() != null
                        && first.getLinkedClass().getSavingThrowProficiencies().contains(ability))
                .orElse(false);
    }

    // Only this service's own rows: any other MANUAL row is the player's.
    private static void removeEarlierAdjustments(Character character) {
        character.getValueModifications().removeIf(ImportAdjustmentService::isAdjustment);
        character.getSavingThrowModifications().removeIf(ImportAdjustmentService::isAdjustment);
        if (character.getSkills() != null) {
            character.getSkills().forEach(s -> s.getModifications().removeIf(ImportAdjustmentService::isAdjustment));
        }
        if (character.getSpeeds() != null) {
            character.getSpeeds().forEach(s -> s.getModifications().removeIf(ImportAdjustmentService::isAdjustment));
        }
        if (character.getSenses() != null) {
            character.getSenses().forEach(s -> s.getModifications().removeIf(ImportAdjustmentService::isAdjustment));
        }
    }

    public static boolean isAdjustment(Modification m) {
        return m.getOrigin() == ModificationOrigin.MANUAL && LABEL.equals(m.getLabel());
    }

    private static void adjustValue(Character character, AdjustableValue slot, Integer imported, Derived derived) {
        addIfDifferent(imported, derived, CharacterValueModification::new, row -> {
            row.setCharacter(character);
            row.setSlot(slot);
            character.getValueModifications().add(row);
        });
    }

    // Final-review ruling: a score's row sits inside the cap at 20, next to
    // the increases. It offsets their whole, uncapped sum, so the derived
    // score equals the stored one (plus the player's own rows on the slot,
    // which keep their effect) and a later pick has room up to 20:
    // stored 19 with +2 gets -2, not the -1 the cap leaves over. A raise on a
    // stored 20 or more has no effect and gets no row. `abilities` must not
    // have a row yet. Scores do not read each other (plan P2), so one
    // derivation serves all of them.
    private void adjustScores(Character character, Map<Ability, Integer> stored, List<Ability> abilities) {
        DerivedSheet sheet = sheetCalculator.derive(character);
        for (Ability ability : abilities) {
            Integer target = stored.get(ability);
            Derived derived = sheet.abilityScores().get(ability);
            if (target == null || derived == null) continue;
            int increases = derived.modifications().stream()
                    .filter(m -> m.getOrigin() == ModificationOrigin.PASSIVE && m.getType() == ModificationType.BONUS
                            && !SheetCalculator.isCapLine(m))
                    .mapToInt(Modification::getValue).sum();
            if (increases != 0 && (target < SheetCalculator.SCORE_CAP || increases < 0)) {
                addScoreRow(character, AdjustableValue.ofScore(ability), -increases);
            }
        }

        // What the increases do not explain (a SET_BASE or OVERRIDE effect of a
        // feature): the row takes the rest of the difference. The player's own
        // rows on the slot are never cancelled: the stored score is the base,
        // so the sheet is to show stored + the player's own BONUS rows, and an
        // own SET_BASE or OVERRIDE row decides the score -- nothing is
        // corrected against it.
        sheet = sheetCalculator.derive(character);
        for (Ability ability : abilities) {
            Integer storedScore = stored.get(ability);
            Derived derived = sheet.abilityScores().get(ability);
            if (storedScore == null || derived == null) continue;
            AdjustableValue slot = AdjustableValue.ofScore(ability);
            List<CharacterValueModification> own = character.getValueModifications().stream()
                    .filter(m -> m.getSlot() == slot && !isAdjustment(m)).toList();
            if (own.stream().anyMatch(m -> m.getType() != ModificationType.BONUS)) continue;
            int rest = storedScore + own.stream().mapToInt(Modification::getValue).sum() - derived.value();
            if (rest == 0) continue;
            CharacterValueModification row = scoreRow(character, slot);
            if (row == null) {
                addScoreRow(character, slot, rest);
            } else if (row.getValue() + rest == 0) {
                character.getValueModifications().remove(row);
            } else {
                row.setValue(row.getValue() + rest);
            }
        }
    }

    private static CharacterValueModification scoreRow(Character character, AdjustableValue slot) {
        return character.getValueModifications().stream()
                .filter(m -> m.getSlot() == slot && isAdjustment(m)).findFirst().orElse(null);
    }

    private static void addScoreRow(Character character, AdjustableValue slot, int value) {
        CharacterValueModification row = new CharacterValueModification();
        row.setType(ModificationType.BONUS);
        row.setOrigin(ModificationOrigin.MANUAL);
        row.setValue(value);
        row.setLabel(LABEL);
        row.setCharacter(character);
        row.setSlot(slot);
        character.getValueModifications().add(row);
    }

    private static void adjustSaves(Character character, ImportedValues imported, DerivedSheet sheet) {
        for (Ability ability : Ability.values()) {
            adjustSave(character, ability, imported.savingThrows().get(ability), sheet.savingThrows().get(ability));
        }
    }

    private static void adjustSave(Character character, Ability ability, Integer imported, Derived derived) {
        addIfDifferent(imported, derived, SavingThrowModification::new, row -> {
            row.setCharacter(character);
            row.setAbility(ability);
            character.getSavingThrowModifications().add(row);
        });
    }

    private static void adjustSkills(Character character, ImportedValues imported, DerivedSheet sheet) {
        if (character.getSkills() == null) return;
        for (CharacterSkill skill : character.getSkills()) {
            addIfDifferent(imported.skills().get(skill), sheet.skills().get(skill), SkillModification::new, row -> {
                row.setCharacterSkill(skill);
                skill.getModifications().add(row);
            });
        }
    }

    // The row goes on the first stored entry of the type: that entry's base
    // is the one SheetCalculator uses, and every entry's rows count.
    private static void adjustSpeeds(Character character, ImportedValues imported, DerivedSheet sheet) {
        if (character.getSpeeds() == null) return;
        for (Map.Entry<?, Integer> target : imported.speeds().entrySet()) {
            SpeedEntry entry = character.getSpeeds().stream()
                    .filter(e -> e.getType() == target.getKey()).findFirst().orElse(null);
            if (entry == null) continue;
            addIfDifferent(target.getValue(), derivedOf(sheet.speeds(), target.getKey()), SpeedModification::new, row -> {
                row.setSpeedEntry(entry);
                entry.getModifications().add(row);
            });
        }
    }

    private static void adjustSenses(Character character, ImportedValues imported, DerivedSheet sheet) {
        if (character.getSenses() == null) return;
        for (Map.Entry<?, Integer> target : imported.senses().entrySet()) {
            SenseEntry entry = character.getSenses().stream()
                    .filter(e -> e.getType() == target.getKey()).findFirst().orElse(null);
            if (entry == null) continue;
            addIfDifferent(target.getValue(), derivedOf(sheet.senses(), target.getKey()), SenseModification::new, row -> {
                row.setSenseEntry(entry);
                entry.getModifications().add(row);
            });
        }
    }

    private static Derived derivedOf(List<? extends DerivedEntry<?>> entries, Object type) {
        return entries.stream().filter(e -> e.type() == type).map(DerivedEntry::derived).findFirst().orElse(null);
    }

    // A row only when both numbers exist and differ.
    private static <M extends Modification> void addIfDifferent(Integer imported, Derived derived,
                                                               Supplier<M> factory, Consumer<M> attach) {
        if (imported == null || derived == null || imported == derived.value()) return;
        M row = factory.get();
        row.setType(ModificationType.BONUS);
        row.setOrigin(ModificationOrigin.MANUAL);
        row.setValue(imported - derived.value());
        row.setLabel(LABEL);
        attach.accept(row);
    }
}
