package org.wolvitor.migrations;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.repos.CharacterFeatPickRepository;
import org.wolvitor.CharacterSheet.repos.CharacterPickRepository;
import org.wolvitor.CharacterSheet.repos.CharacterSpellRepository;
import org.wolvitor.Classes.repos.SpellEffectRepository;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellListRepository;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.Spells.services.SpellManagementService;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.dtos.Spells.SpellDTO;
import org.wolvitor.dtos.Spells.SpellRequestDTO;
import org.wolvitor.dtos.Spells.SpellUpcastRowDTO;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellSchool;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

// E0 review finding, carried over from the seeder path: a DM edit that
// re-sends upcast rows at a level the spell already has used to clear() and
// add() within one flush. Hibernate orders the new rows' INSERTs before the
// orphanRemoval DELETEs, so the insert collided with the still-present old
// row on spell_upcast_rows_spell_id_level_key. SpellManagementServiceTest
// mocks the repository and never flushes, so only a real Postgres schema
// with that UNIQUE constraint can show it.
//
// No @Import and no extra properties on purpose: this reuses the plain
// PostgresMigrationTestBase context (and its pool) instead of adding one
// more to the shared container's max_connections. The service is built with
// `new`, like SrdSpellSeederTest's appliers -- the @DataJpaTest per-method
// transaction stands in for updateSpell's own @Transactional.
class SpellUpcastEditFlushTest extends PostgresMigrationTestBase {

    @Autowired
    private SpellRepository spellRepository;
    @Autowired
    private CampaignRepository campaignRepository;
    @Autowired
    private SpellListRepository spellListRepository;
    @Autowired
    private CharacterSpellRepository characterSpellRepository;
    @Autowired
    private SpellEffectRepository spellEffectRepository;
    @Autowired
    private CharacterFeatPickRepository characterFeatPickRepository;
    @Autowired
    private CharacterPickRepository characterPickRepository;
    @Autowired
    private TestEntityManager entityManager;

    private SpellManagementService service;

    @BeforeEach
    void buildService() {
        service = new SpellManagementService(spellRepository, campaignRepository, spellListRepository,
                characterSpellRepository, spellEffectRepository, characterFeatPickRepository,
                characterPickRepository);
    }

    private User dm;
    private Campaign campaign;

    private void seedCampaign() {
        dm = entityManager.persist(new User(null, "DM", "dm@spell-upcast-edit.invalid",
                null, null, true, null, null));
        campaign = entityManager.persist(new Campaign("Spell Upcast Edit Campaign", "code-sue-1",
                new ArrayList<>(List.of(dm)), dm, Collections.emptyList(),
                new SettingsEntity(null, "Spell Upcast Edit Campaign", false)));
        entityManager.flush();
    }

    private static SpellUpcastRowDTO row(int level, int dieAmount) {
        SpellUpcastRowDTO row = new SpellUpcastRowDTO();
        row.setLevel(level);
        row.setDieAmount(dieAmount);
        row.setDieType(DamageDie.D6);
        return row;
    }

    private static SpellRequestDTO request(List<SpellUpcastRowDTO> upcastRows) {
        SpellRequestDTO request = new SpellRequestDTO();
        request.setName("Homebrew Burst");
        request.setLevel(1);
        request.setSchool(SpellSchool.EVOCATION);
        request.setCastingTime(CastingTime.ACTION);
        request.setCastingTimeAmount(1);
        request.setRangeType(RangeType.RANGED);
        request.setRangeFeet(60);
        request.setAreaOfEffectShape(AreaOfEffectShape.NONE);
        request.setVerbalComponent(true);
        request.setDurationUnit(DurationUnit.INSTANTANEOUS);
        request.setDescription("A homebrew test spell.");
        request.setUpcastRows(upcastRows);
        return request;
    }

    private SpellDTO body(ResponseEntity<?> response) {
        assertThat(response.getStatusCode()).isIn(HttpStatus.OK, HttpStatus.CREATED);
        return (SpellDTO) response.getBody();
    }

    @Test
    void reSendingUpcastRowsAtExistingLevelsFlushesOnPostgres() {
        seedCampaign();
        Long spellId = body(service.createSpell(campaign.getId(), dm.getId(),
                request(List.of(row(2, 2), row(3, 3))))).getId();
        entityManager.flush();
        entityManager.clear();

        // Same levels, new dice: the ordinary "DM tweaks a row" edit.
        body(service.updateSpell(campaign.getId(), dm.getId(), spellId,
                request(List.of(row(2, 4), row(3, 5), row(4, 6)))));
        entityManager.flush();
        entityManager.clear();

        SpellDTO reloaded = SpellManagementService.toDto(
                entityManager.find(Spell.class, spellId));
        assertThat(reloaded.getUpcastRows())
                .extracting(SpellUpcastRowDTO::getLevel, SpellUpcastRowDTO::getDieAmount)
                .containsExactly(
                        tuple(2, 4),
                        tuple(3, 5),
                        tuple(4, 6));
    }

    @Test
    void aSecondEditInTheSamePersistenceContextStillReplacesTheRows() {
        // The seeder's second flush guards a stale collection snapshot: after
        // an IDENTITY insert, a later clear() in the same context could be
        // seen as a no-op and skip the DELETE. Two edits back to back, with
        // no clear() between them, is exactly that shape.
        seedCampaign();
        Long spellId = body(service.createSpell(campaign.getId(), dm.getId(),
                request(List.of(row(2, 2))))).getId();
        entityManager.flush();

        body(service.updateSpell(campaign.getId(), dm.getId(), spellId, request(List.of(row(2, 4)))));
        entityManager.flush();
        body(service.updateSpell(campaign.getId(), dm.getId(), spellId, request(List.of(row(2, 7)))));
        entityManager.flush();
        entityManager.clear();

        SpellDTO reloaded = SpellManagementService.toDto(
                entityManager.find(Spell.class, spellId));
        assertThat(reloaded.getUpcastRows())
                .extracting(SpellUpcastRowDTO::getLevel, SpellUpcastRowDTO::getDieAmount)
                .containsExactly(tuple(2, 7));
    }
}
