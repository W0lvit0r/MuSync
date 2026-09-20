package org.wolvitor.Spells.importer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellUpcastRow;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellSchool;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class Open5eSpellImportServiceTest {

    @Mock
    private Open5eSpellClient open5eSpellClient;
    @Mock
    private SpellRepository spellRepository;

    private Open5eSpellImportService service() {
        return new Open5eSpellImportService(open5eSpellClient, spellRepository);
    }

    // Field values copied verbatim from the live API response captured
    // during design for Fireball (document__key=srd-2014).
    private Open5eSpellDTO fireball() {
        Open5eSpellDTO dto = new Open5eSpellDTO();
        dto.setName("Fireball");
        dto.setLevel(3);
        Open5eSpellSchoolDTO school = new Open5eSpellSchoolDTO();
        school.setName("Evocation");
        school.setKey("evocation");
        dto.setSchool(school);
        dto.setDesc("A bright streak flashes from your pointing finger...");
        dto.setHigherLevel("When you cast this spell using a spell slot of 4th level or higher...");
        dto.setCastingTime("action");
        dto.setRangeText("150 feet");
        dto.setRange(150);
        dto.setVerbal(true);
        dto.setSomatic(true);
        dto.setMaterial(true);
        dto.setMaterialSpecified("A tiny ball of bat guano and sulfur.");
        dto.setRitual(false);
        dto.setConcentration(false);
        dto.setDuration("instantaneous");
        dto.setShapeType("sphere");
        dto.setShapeSize(20);
        return dto;
    }

    @Test
    void importsNewSpellsMappingAllFields() {
        when(open5eSpellClient.fetchAllSrdSpells()).thenReturn(List.of(fireball()));
        when(spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Fireball")).thenReturn(Optional.empty());
        when(spellRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ResponseEntity<?> response = service().importSrdSpells();

        assertThat(response.getBody()).isEqualTo(
                Map.of("imported", 1, "enriched", 0, "skipped", 0, "failed", 0, "total", 1));
        verify(spellRepository).save(argThat(spell ->
                spell.getCampaignId() == null
                        && spell.getName().equals("Fireball")
                        && spell.getLevel() == 3
                        && spell.getSchool() == SpellSchool.EVOCATION
                        && spell.getCastingTime() == CastingTime.ACTION
                        && spell.getCastingTimeAmount() == 1
                        && spell.getRangeType() == RangeType.RANGED
                        && spell.getRangeFeet().equals(150)
                        && spell.getAreaOfEffectShape() == AreaOfEffectShape.SPHERE
                        && spell.getAreaOfEffectSize().equals(20)
                        && spell.getAreaOfEffectSize2() == null
                        && spell.isVerbalComponent()
                        && spell.isSomaticComponent()
                        && spell.isMaterialComponent()
                        && spell.getMaterialDescription().equals("A tiny ball of bat guano and sulfur.")
                        && !spell.isConcentration()
                        && !spell.isRitual()
                        && spell.getDuration() == 0
                        && spell.getDurationUnit() == DurationUnit.INSTANTANEOUS));
    }

    @Test
    void enrichesExistingPristineGlobalSpellWithMechanicsInsteadOfSkippingIt() {
        // The spell already exists (every deployed DB already holds all 319
        // SRD spells) but was inserted before the mechanics columns existed,
        // so attackRoll/saveAbility/damages are all still at their defaults.
        Open5eSpellDTO fireball = fireball();
        fireball.setSavingThrowAbility("dexterity");
        fireball.setDamageRoll("8d6");
        fireball.setDamageTypes(List.of("fire"));
        Spell existing = new Spell();
        existing.setName("Fireball");
        // A DM's prior hand-edit, deliberately different from the incoming
        // payload's own description/level -- proves the enrich path leaves
        // non-mechanics fields alone rather than merely not asserting on
        // them. name is excluded: it's what the lookup matches on and could
        // "survive" for the wrong reason.
        existing.setDescription("DM's hand-edited description");
        existing.setLevel(5);

        when(open5eSpellClient.fetchAllSrdSpells()).thenReturn(List.of(fireball));
        when(spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Fireball")).thenReturn(Optional.of(existing));
        when(spellRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ResponseEntity<?> response = service().importSrdSpells();

        assertThat(response.getBody()).isEqualTo(
                Map.of("imported", 0, "enriched", 1, "skipped", 0, "failed", 0, "total", 1));
        verify(spellRepository).save(same(existing));
        assertThat(existing.getSaveAbility()).isEqualTo(Ability.DEX);
        assertThat(existing.getDamages()).hasSize(1);
        assertThat(existing.getDamages().get(0).getDamageType()).isEqualTo(DamageTypes.FIRE);
        // Non-mechanics fields are deliberately never touched by the enrich
        // path -- asserted here, not just claimed, so a future edit to
        // toMechanics that starts writing them gets caught by the suite.
        assertThat(existing.getDescription()).isEqualTo("DM's hand-edited description");
        assertThat(existing.getLevel()).isEqualTo(5);
    }

    @Test
    void leavesExistingSpellWithDamagesAlreadySetCompletelyUntouched() {
        // Exactly the shape a partial hand-curation pass would leave behind:
        // damages filled in, attackRoll/saveAbility still at their defaults.
        // An unconditional update would silently clobber this curation on
        // the next import -- the pristine check must refuse to touch it.
        Damage curatedDamage = new Damage();
        curatedDamage.setDie(DamageDie.D8);
        curatedDamage.setAmount(8);
        curatedDamage.setDamageType(DamageTypes.FIRE);
        Spell existing = new Spell();
        existing.setName("Fireball");
        curatedDamage.setSpell(existing);
        existing.getDamages().add(curatedDamage);

        Open5eSpellDTO fireball = fireball();
        fireball.setSavingThrowAbility("dexterity");
        fireball.setDamageRoll("999d6");
        fireball.setDamageTypes(List.of("cold"));

        when(open5eSpellClient.fetchAllSrdSpells()).thenReturn(List.of(fireball));
        when(spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Fireball")).thenReturn(Optional.of(existing));

        ResponseEntity<?> response = service().importSrdSpells();

        assertThat(response.getBody()).isEqualTo(
                Map.of("imported", 0, "enriched", 0, "skipped", 1, "failed", 0, "total", 1));
        verify(spellRepository, never()).save(any());
        assertThat(existing.isAttackRoll()).isFalse();
        assertThat(existing.getSaveAbility()).isNull();
        assertThat(existing.getDamages()).hasSize(1);
        assertThat(existing.getDamages().get(0)).isSameAs(curatedDamage);
        assertThat(existing.getDamages().get(0).getDie()).isEqualTo(DamageDie.D8);
        assertThat(existing.getDamages().get(0).getAmount()).isEqualTo(8);
        assertThat(existing.getDamages().get(0).getDamageType()).isEqualTo(DamageTypes.FIRE);
    }

    @Test
    void leavesExistingSpellWithAttackRollAlreadySetCompletelyUntouched() {
        Spell existing = new Spell();
        existing.setName("Fireball");
        existing.setAttackRoll(true);

        Open5eSpellDTO fireball = fireball();
        fireball.setSavingThrowAbility("dexterity");

        when(open5eSpellClient.fetchAllSrdSpells()).thenReturn(List.of(fireball));
        when(spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Fireball")).thenReturn(Optional.of(existing));

        ResponseEntity<?> response = service().importSrdSpells();

        assertThat(response.getBody()).isEqualTo(
                Map.of("imported", 0, "enriched", 0, "skipped", 1, "failed", 0, "total", 1));
        verify(spellRepository, never()).save(any());
        assertThat(existing.isAttackRoll()).isTrue();
        assertThat(existing.getSaveAbility()).isNull();
        assertThat(existing.getDamages()).isEmpty();
    }

    // Of the 319 SRD spells, 118 carry a saving throw and only 61 carry a
    // damage roll -- "saveAbility set, attackRoll false, no damages" is the
    // single largest shape a partial import or curation pass would leave
    // behind, so it gets its own dedicated case alongside the damages-only
    // and attackRoll-only ones above.
    @Test
    void leavesExistingSpellWithSaveAbilityAlreadySetCompletelyUntouched() {
        Spell existing = new Spell();
        existing.setName("Fireball");
        existing.setSaveAbility(Ability.DEX);

        Open5eSpellDTO fireball = fireball();
        fireball.setSavingThrowAbility("constitution");
        fireball.setAttackRoll(true);
        fireball.setDamageRoll("8d6");
        fireball.setDamageTypes(List.of("fire"));

        when(open5eSpellClient.fetchAllSrdSpells()).thenReturn(List.of(fireball));
        when(spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Fireball")).thenReturn(Optional.of(existing));

        ResponseEntity<?> response = service().importSrdSpells();

        assertThat(response.getBody()).isEqualTo(
                Map.of("imported", 0, "enriched", 0, "skipped", 1, "failed", 0, "total", 1));
        verify(spellRepository, never()).save(any());
        assertThat(existing.isAttackRoll()).isFalse();
        assertThat(existing.getSaveAbility()).isEqualTo(Ability.DEX);
        assertThat(existing.getDamages()).isEmpty();
    }

    // Exactly the shape a DM's hand-authored upcast table leaves behind on a
    // utility spell: no attack roll, no save, no damage rows -- curated
    // upcast rows only. isPristineMechanics must count upcast rows too, or
    // this spell is wrongly treated as never curated and toUpcastRows
    // silently rebuilds (or, if Open5e has no casting_options, wipes) the
    // DM's table from the incoming payload. Deliberately does NOT also set
    // damages/attackRoll/saveAbility: the existing damages.isEmpty() clause
    // would carry a test like that, masking a deleted upcast-rows clause.
    @Test
    void leavesExistingSpellWithCuratedUpcastRowsCompletelyUntouched() {
        SpellUpcastRow curatedRow = new SpellUpcastRow();
        curatedRow.setLevel(4);
        curatedRow.setTargetCount(2);
        Spell existing = new Spell();
        existing.setName("Fireball");
        curatedRow.setSpell(existing);
        existing.getUpcastRows().add(curatedRow);

        // A raw payload that, if the pristine check let it through, would
        // write a different row (damage instead of target count) at the
        // same level.
        Open5eSpellDTO fireball = fireball();
        Open5eCastingOptionDTO differentOption = new Open5eCastingOptionDTO();
        differentOption.setType("slot_level_4");
        differentOption.setDamageRoll("9d6");
        fireball.setCastingOptions(List.of(differentOption));

        when(open5eSpellClient.fetchAllSrdSpells()).thenReturn(List.of(fireball));
        when(spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Fireball")).thenReturn(Optional.of(existing));

        ResponseEntity<?> response = service().importSrdSpells();

        assertThat(response.getBody()).isEqualTo(
                Map.of("imported", 0, "enriched", 0, "skipped", 1, "failed", 0, "total", 1));
        verify(spellRepository, never()).save(any());
        assertThat(existing.getUpcastRows()).hasSize(1);
        assertThat(existing.getUpcastRows().get(0)).isSameAs(curatedRow);
        assertThat(existing.getUpcastRows().get(0).getLevel()).isEqualTo(4);
        assertThat(existing.getUpcastRows().get(0).getTargetCount()).isEqualTo(2);
        assertThat(existing.getUpcastRows().get(0).getDieAmount()).isNull();
    }

    @Test
    void countersAddUpToTheNumberFetched() {
        Open5eSpellDTO newSpell = fireball();
        newSpell.setName("New Spell");

        Open5eSpellDTO enrichable = fireball();
        enrichable.setName("Enrichable Spell");
        Spell pristineExisting = new Spell();
        pristineExisting.setName("Enrichable Spell");

        Open5eSpellDTO alreadyCurated = fireball();
        alreadyCurated.setName("Curated Spell");
        Spell curatedExisting = new Spell();
        curatedExisting.setName("Curated Spell");
        curatedExisting.setAttackRoll(true);

        Open5eSpellDTO malformed = fireball();
        malformed.setName("Malformed Spell");
        malformed.setSchool(null);

        when(open5eSpellClient.fetchAllSrdSpells())
                .thenReturn(List.of(newSpell, enrichable, alreadyCurated, malformed));
        when(spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("New Spell")).thenReturn(Optional.empty());
        when(spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Enrichable Spell"))
                .thenReturn(Optional.of(pristineExisting));
        when(spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Curated Spell"))
                .thenReturn(Optional.of(curatedExisting));
        when(spellRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ResponseEntity<?> response = service().importSrdSpells();

        assertThat(response.getBody()).isEqualTo(
                Map.of("imported", 1, "enriched", 1, "skipped", 1, "failed", 1, "total", 4));
    }

    @Test
    void importContinuesAfterOneSpellFailsToMap() {
        // Open5e's live data is inconsistent enough that a missing school is
        // plausible; whatever the cause, one bad record must not abort the
        // remaining ~300.
        Open5eSpellDTO schoolless = fireball();
        schoolless.setName("Malformed Spell");
        schoolless.setSchool(null);

        when(open5eSpellClient.fetchAllSrdSpells()).thenReturn(List.of(schoolless, fireball()));
        when(spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Malformed Spell")).thenReturn(Optional.empty());
        when(spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Fireball")).thenReturn(Optional.empty());
        when(spellRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ResponseEntity<?> response = service().importSrdSpells();

        assertThat(response.getBody()).isEqualTo(
                Map.of("imported", 1, "enriched", 0, "skipped", 0, "failed", 1, "total", 2));
        verify(spellRepository, times(1)).save(argThat(spell -> spell.getName().equals("Fireball")));
    }

    @Test
    void importMapsSelfRangeSpellWithNoAreaOfEffectToNullFields() {
        // Field values copied verbatim from the live API response captured
        // during design for Alter Self (document__key=srd-2014).
        Open5eSpellDTO alterSelf = new Open5eSpellDTO();
        alterSelf.setName("Alter Self");
        alterSelf.setLevel(2);
        Open5eSpellSchoolDTO school = new Open5eSpellSchoolDTO();
        school.setName("Transmutation");
        school.setKey("transmutation");
        alterSelf.setSchool(school);
        alterSelf.setDesc("You assume a different form...");
        alterSelf.setHigherLevel("");
        alterSelf.setCastingTime("action");
        alterSelf.setRangeText("Self");
        alterSelf.setRange(0);
        alterSelf.setVerbal(true);
        alterSelf.setSomatic(true);
        alterSelf.setMaterial(false);
        alterSelf.setMaterialSpecified("");
        alterSelf.setRitual(false);
        alterSelf.setConcentration(true);
        alterSelf.setDuration("1 hour");
        alterSelf.setShapeType(null);
        alterSelf.setShapeSize(null);

        when(open5eSpellClient.fetchAllSrdSpells()).thenReturn(List.of(alterSelf));
        when(spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Alter Self")).thenReturn(Optional.empty());
        when(spellRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service().importSrdSpells();

        verify(spellRepository).save(argThat(spell ->
                spell.getName().equals("Alter Self")
                        && spell.getRangeType() == RangeType.SELF
                        && spell.getRangeFeet() == null
                        && spell.getAreaOfEffectShape() == AreaOfEffectShape.NONE
                        && spell.getAreaOfEffectSize() == null
                        && spell.getDurationUnit() == DurationUnit.HOUR
                        && spell.getDuration() == 1));
    }

    @Test
    void blankMaterialSpecifiedBecomesNullMaterialDescription() {
        Open5eSpellDTO acidSplash = fireball();
        acidSplash.setName("Acid Splash");
        acidSplash.setMaterial(false);
        acidSplash.setMaterialSpecified("");
        when(open5eSpellClient.fetchAllSrdSpells()).thenReturn(List.of(acidSplash));
        when(spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("Acid Splash")).thenReturn(Optional.empty());
        when(spellRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service().importSrdSpells();

        verify(spellRepository).save(argThat(spell -> spell.getMaterialDescription() == null));
    }
}
