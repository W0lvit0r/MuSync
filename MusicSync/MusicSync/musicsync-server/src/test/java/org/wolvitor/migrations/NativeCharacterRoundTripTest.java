package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.TestPropertySource;
import org.wolvitor.CharacterSheet.derived.SheetCalculator;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.repos.CharacterRepository;
import org.wolvitor.CharacterSheet.services.CharacterDraftValidator;
import org.wolvitor.CharacterSheet.services.CharacterEditorService;
import org.wolvitor.CharacterSheet.utils.CharacterDtoAssembler;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.services.SpeciesCatalog;
import org.wolvitor.Classes.services.SpeciesLinker;
import org.wolvitor.Classes.services.SubclassCatalog;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.CharacterSheet.CharacterDTO;
import org.wolvitor.dtos.CharacterSheet.CharacterDraftDTO;
import org.wolvitor.dtos.CharacterSheet.ClassEntryDraftDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.Die;
import org.wolvitor.enums.SizeEnum;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// A native character stores inputs only; the sheet is derived on read. This
// runs the real schema: create, flush, reload from the database, derive.
@Import({CharacterEditorService.class, CharacterDraftValidator.class, SubclassCatalog.class,
        SpeciesCatalog.class, SpeciesLinker.class, CharacterDtoAssembler.class, SheetCalculator.class})
@TestPropertySource(properties = {
        "spring.datasource.hikari.maximum-pool-size=3",
        "spring.datasource.hikari.minimum-idle=1"
})
class NativeCharacterRoundTripTest extends PostgresMigrationTestBase {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private CharacterEditorService service;
    @Autowired
    private CharacterRepository characterRepository;
    @Autowired
    private CharacterDtoAssembler assembler;

    @Test
    void fighterThreeDerivesFromStoredInputsAfterReload() {
        User player = entityManager.persist(new User(null, "Player", "player@native-round-trip.invalid", null, null, true, null));
        Campaign campaign = entityManager.persist(new Campaign("Native Round Trip", "code-native-rt",
                new ArrayList<>(List.of(player)), player, Collections.emptyList(),
                new SettingsEntity(null, "Native Round Trip", false)));
        CharacterClass fighter = new CharacterClass(null, null, "Round Trip Fighter", new ArrayList<>());
        fighter.setHitDie(Die.D10);
        fighter.getSavingThrowProficiencies().addAll(List.of(Ability.STR, Ability.CON));
        entityManager.persist(fighter);
        Species parent = entityManager.persist(new Species(null, null, null, "Round Trip Parent"));
        Species dwarf = new Species(null, null, parent, "Round Trip Dwarf");
        dwarf.getSizes().add(SizeEnum.MEDIUM);
        entityManager.persist(dwarf);
        parent.getSubspecies().add(dwarf);
        entityManager.flush();

        CharacterDraftDTO draft = new CharacterDraftDTO();
        draft.setName("Thorin");
        ClassEntryDraftDTO entry = new ClassEntryDraftDTO();
        entry.setClassId(fighter.getId());
        entry.setLevel(3);
        draft.setClasses(new ArrayList<>(List.of(entry)));
        draft.setSpeciesId(dwarf.getId());
        Map<Ability, Integer> scores = new EnumMap<>(Ability.class);
        for (Ability ability : Ability.values()) {
            scores.put(ability, 10);
        }
        scores.put(Ability.CON, 14);
        draft.setAbilities(scores);

        ResponseEntity<?> response = service.create(campaign.getId(), player.getId(), draft);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Long id = ((CharacterDTO) response.getBody()).getId();
        entityManager.flush();
        entityManager.clear();

        Character reloaded = characterRepository.findById(id).orElseThrow();
        CharacterDTO dto = assembler.toDto(reloaded);

        assertThat(dto.getProficiencyBonus().getValue()).isEqualTo(2);
        // 10 (first level) + 6 + 6 (two average d10 levels) + 3 x 2 (CON 14 = +2 per level) = 28
        assertThat(dto.getMaxHp().getValue()).isEqualTo(28);
        assertThat(dto.isSavingThrowStrengthProficient()).isTrue();
        assertThat(dto.isSavingThrowConstitutionProficient()).isTrue();
        assertThat(dto.isSavingThrowDexterityProficient()).isFalse();
        assertThat(dto.isSavingThrowIntelligenceProficient()).isFalse();
        assertThat(dto.isSavingThrowWisdomProficient()).isFalse();
        assertThat(dto.isSavingThrowCharismaProficient()).isFalse();
    }
}
