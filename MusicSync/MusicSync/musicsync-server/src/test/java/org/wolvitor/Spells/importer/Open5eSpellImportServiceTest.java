package org.wolvitor.Spells.importer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellSchool;

import java.util.List;
import java.util.Map;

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
        when(spellRepository.existsByCampaignIdIsNullAndNameIgnoreCase("Fireball")).thenReturn(false);
        when(spellRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ResponseEntity<?> response = service().importSrdSpells();

        assertThat(response.getBody()).isEqualTo(Map.of("imported", 1, "skipped", 0, "failed", 0, "total", 1));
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
    void skipsSpellsThatAlreadyExist() {
        when(open5eSpellClient.fetchAllSrdSpells()).thenReturn(List.of(fireball()));
        when(spellRepository.existsByCampaignIdIsNullAndNameIgnoreCase("Fireball")).thenReturn(true);

        ResponseEntity<?> response = service().importSrdSpells();

        assertThat(response.getBody()).isEqualTo(Map.of("imported", 0, "skipped", 1, "failed", 0, "total", 1));
        verify(spellRepository, never()).save(any());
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
        when(spellRepository.existsByCampaignIdIsNullAndNameIgnoreCase("Malformed Spell")).thenReturn(false);
        when(spellRepository.existsByCampaignIdIsNullAndNameIgnoreCase("Fireball")).thenReturn(false);
        when(spellRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ResponseEntity<?> response = service().importSrdSpells();

        assertThat(response.getBody()).isEqualTo(Map.of("imported", 1, "skipped", 0, "failed", 1, "total", 2));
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
        when(spellRepository.existsByCampaignIdIsNullAndNameIgnoreCase("Alter Self")).thenReturn(false);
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
        when(spellRepository.existsByCampaignIdIsNullAndNameIgnoreCase("Acid Splash")).thenReturn(false);
        when(spellRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service().importSrdSpells();

        verify(spellRepository).save(argThat(spell -> spell.getMaterialDescription() == null));
    }
}
