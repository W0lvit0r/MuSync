package org.wolvitor.CharacterSheet.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.TestPropertySource;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterFeat;
import org.wolvitor.CharacterSheet.entities.CharacterUseState;
import org.wolvitor.CharacterSheet.repos.CharacterUseStateRepository;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.SpellEffect;
import org.wolvitor.Inventory.services.CharacterInventoryService;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.CharacterSheet.RestRequestDTO;
import org.wolvitor.dtos.CharacterSheet.UseStateRequestDTO;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SpellAccessType;
import org.wolvitor.migrations.PostgresMigrationTestBase;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// Task 2 (E2 sheet-parity backend plan): use-state upsert and rest routes.
// Testcontainers, real Postgres -- same base as SubclassBudgetTest, because
// the upsert's find-or-create relies on V33's partial unique indexes
// (per-feat-copy independence) and the rest routes lazily read
// Feature.regainAt/SpellEffect.regainAt off real persisted rows.
// M8: this @Import set is unique among the Postgres-backed test classes, so
// it gets its own cached Spring context and its own HikariCP pool alongside
// every other one that stays open for the rest of the suite -- capped the
// same way FeatTreeFlushTest caps its own, to keep this context's share of
// the shared container's max_connections modest.
@Import({CharacterUseStateService.class, CharacterInventoryService.class})
@TestPropertySource(properties = {
        "spring.datasource.hikari.maximum-pool-size=3",
        "spring.datasource.hikari.minimum-idle=1"
})
class CharacterUseStateServiceTest extends PostgresMigrationTestBase {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private CharacterUseStateService service;
    @Autowired
    private CharacterUseStateRepository characterUseStateRepository;

    private User dm;
    private User player;
    private User outsider;
    private Campaign campaign;

    @BeforeEach
    void seedCampaign() {
        dm = entityManager.persist(new User(null, "DM", "dm@use-state.invalid", null, null, true, null));
        player = entityManager.persist(new User(null, "Player", "player@use-state.invalid", null, null, true, null));
        outsider = entityManager.persist(new User(null, "Outsider", "outsider@use-state.invalid", null, null, true, null));
        campaign = entityManager.persist(new Campaign("Use State Campaign", "code-use-state",
                new ArrayList<>(List.of(dm, player)), dm, Collections.emptyList(),
                new SettingsEntity(null, "Use State Campaign", false)));
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private Character character(String name, Long ownerId) {
        Character character = new Character();
        character.setCampaignId(campaign.getId());
        character.setOwnerId(ownerId);
        character.setName(name);
        return entityManager.persist(character);
    }

    private CharacterClass characterClass(String name) {
        return entityManager.persist(new CharacterClass(null, null, name, new ArrayList<>()));
    }

    private Feature feature(CharacterClass cls, String name, RegainAt regainAt) {
        Feature feature = new Feature(null, cls, 1, "d", null, regainAt, null, null);
        feature.setName(name);
        return entityManager.persist(feature);
    }

    private SpellEffect spellEffect(RegainAt regainAt) {
        SpellEffect spellEffect = new SpellEffect();
        spellEffect.setAccessType(SpellAccessType.LIMITED);
        spellEffect.setMaxUses(3);
        spellEffect.setRegainAt(regainAt);
        return entityManager.persist(spellEffect);
    }

    // M3: a non-LIMITED spell effect (no maxUses/regainAt of its own --
    // SpellEffect's own enforcement: both set iff accessType == LIMITED).
    private SpellEffect nonLimitedSpellEffect(SpellAccessType accessType) {
        SpellEffect spellEffect = new SpellEffect();
        spellEffect.setAccessType(accessType);
        return entityManager.persist(spellEffect);
    }

    private CharacterFeat characterFeat(Character character, String featName, int position) {
        CharacterFeat characterFeat = new CharacterFeat(null, character, featName, null, position);
        return entityManager.persist(characterFeat);
    }

    private UseStateRequestDTO useState(Long featureId, Long spellEffectId, Long characterFeatId, Integer used) {
        UseStateRequestDTO dto = new UseStateRequestDTO();
        dto.setFeatureId(featureId);
        dto.setSpellEffectId(spellEffectId);
        dto.setCharacterFeatId(characterFeatId);
        dto.setUsed(used);
        return dto;
    }

    private RestRequestDTO rest(RegainAt restType) {
        RestRequestDTO dto = new RestRequestDTO();
        dto.setRestType(restType);
        return dto;
    }

    // --- upsert ------------------------------------------------------------

    @Test
    void upsertCreatesThenUpdatesInPlace() {
        Character pc = character("Upsert Pip", player.getId());
        CharacterClass cls = characterClass("Upsert Class");
        Feature rage = feature(cls, "Rage", RegainAt.LONG_REST);
        flushAndClear();

        ResponseEntity<?> created = service.setUseState(campaign.getId(), player.getId(), pc.getId(),
                useState(rage.getId(), null, null, 1));
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((Map<String, Object>) created.getBody()).containsEntry("used", 1);

        flushAndClear();
        List<CharacterUseState> afterCreate = characterUseStateRepository.findByCharacter_Id(pc.getId());
        assertThat(afterCreate).singleElement().satisfies(row -> assertThat(row.getUsed()).isEqualTo(1));
        Long rowId = afterCreate.get(0).getId();

        ResponseEntity<?> updated = service.setUseState(campaign.getId(), player.getId(), pc.getId(),
                useState(rage.getId(), null, null, 2));
        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((Map<String, Object>) updated.getBody()).containsEntry("used", 2);

        flushAndClear();
        List<CharacterUseState> afterUpdate = characterUseStateRepository.findByCharacter_Id(pc.getId());
        assertThat(afterUpdate).singleElement().satisfies(row -> {
            assertThat(row.getId()).isEqualTo(rowId);
            assertThat(row.getUsed()).isEqualTo(2);
        });
    }

    @Test
    void upsertWithUsedZeroKeepsRowRatherThanDeletingIt() {
        Character pc = character("Zero Pip", player.getId());
        CharacterClass cls = characterClass("Zero Class");
        Feature rage = feature(cls, "Rage", RegainAt.LONG_REST);
        flushAndClear();

        service.setUseState(campaign.getId(), player.getId(), pc.getId(), useState(rage.getId(), null, null, 2));
        flushAndClear();
        ResponseEntity<?> zeroed = service.setUseState(campaign.getId(), player.getId(), pc.getId(),
                useState(rage.getId(), null, null, 0));
        assertThat(zeroed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((Map<String, Object>) zeroed.getBody()).containsEntry("used", 0);

        flushAndClear();
        assertThat(characterUseStateRepository.findByCharacter_Id(pc.getId()))
                .singleElement()
                .satisfies(row -> assertThat(row.getUsed()).isZero());
    }

    @Test
    void perFeatCopyCountersStayIndependent() {
        Character pc = character("Repeatable Feat Pip", player.getId());
        CharacterClass cls = characterClass("Feat Class");
        Feature feature = feature(cls, "Extra Uses", RegainAt.SHORT_REST);
        CharacterFeat copyOne = characterFeat(pc, "War Caster", 0);
        CharacterFeat copyTwo = characterFeat(pc, "War Caster", 1);
        flushAndClear();

        service.setUseState(campaign.getId(), player.getId(), pc.getId(),
                useState(feature.getId(), null, copyOne.getId(), 1));
        service.setUseState(campaign.getId(), player.getId(), pc.getId(),
                useState(feature.getId(), null, copyTwo.getId(), 3));

        flushAndClear();
        List<CharacterUseState> rows = characterUseStateRepository.findByCharacter_Id(pc.getId());
        assertThat(rows).hasSize(2);
        assertThat(characterUseStateRepository
                .findByCharacter_IdAndFeature_IdAndCharacterFeat_Id(pc.getId(), feature.getId(), copyOne.getId()))
                .get().extracting(CharacterUseState::getUsed).isEqualTo(1);
        assertThat(characterUseStateRepository
                .findByCharacter_IdAndFeature_IdAndCharacterFeat_Id(pc.getId(), feature.getId(), copyTwo.getId()))
                .get().extracting(CharacterUseState::getUsed).isEqualTo(3);
    }

    @Test
    void spellEffectCounterIndependentOfFeatureCounter() {
        Character pc = character("Caster Pip", player.getId());
        CharacterClass cls = characterClass("Caster Class");
        Feature feature = feature(cls, "Channel Divinity", RegainAt.SHORT_REST);
        SpellEffect effect = spellEffect(RegainAt.LONG_REST);
        flushAndClear();

        service.setUseState(campaign.getId(), player.getId(), pc.getId(),
                useState(feature.getId(), null, null, 1));
        service.setUseState(campaign.getId(), player.getId(), pc.getId(),
                useState(null, effect.getId(), null, 2));

        flushAndClear();
        List<CharacterUseState> rows = characterUseStateRepository.findByCharacter_Id(pc.getId());
        assertThat(rows).hasSize(2);
        assertThat(characterUseStateRepository
                .findByCharacter_IdAndFeature_IdAndCharacterFeatIsNull(pc.getId(), feature.getId()))
                .get().extracting(CharacterUseState::getUsed).isEqualTo(1);
        assertThat(characterUseStateRepository
                .findByCharacter_IdAndSpellEffect_IdAndCharacterFeatIsNull(pc.getId(), effect.getId()))
                .get().extracting(CharacterUseState::getUsed).isEqualTo(2);
    }

    // --- M3: LIMITED gate on spell effects ------------------------------------

    @Test
    void nonLimitedSpellEffectIsBadRequest() {
        Character pc = character("Non Limited Pip", player.getId());
        SpellEffect effect = nonLimitedSpellEffect(SpellAccessType.PERMANENT);
        flushAndClear();

        ResponseEntity<?> response = service.setUseState(campaign.getId(), player.getId(), pc.getId(),
                useState(null, effect.getId(), null, 1));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat((Map<String, Object>) response.getBody())
                .containsEntry("message", "useState is only tracked for LIMITED spell effects");
        flushAndClear();
        assertThat(characterUseStateRepository.findByCharacter_Id(pc.getId())).isEmpty();
    }

    @Test
    void limitedSpellEffectStillWorks() {
        Character pc = character("Limited Pip", player.getId());
        SpellEffect effect = spellEffect(RegainAt.LONG_REST);
        flushAndClear();

        ResponseEntity<?> response = service.setUseState(campaign.getId(), player.getId(), pc.getId(),
                useState(null, effect.getId(), null, 1));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((Map<String, Object>) response.getBody()).containsEntry("used", 1);
    }

    // --- validation ----------------------------------------------------------

    @Test
    void neitherFeatureNorSpellEffectSetIsBadRequest() {
        Character pc = character("Neither Pip", player.getId());
        flushAndClear();

        ResponseEntity<?> response = service.setUseState(campaign.getId(), player.getId(), pc.getId(),
                useState(null, null, null, 1));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat((Map<String, Object>) response.getBody())
                .containsEntry("message", "exactly one of featureId and spellEffectId must be set");
    }

    @Test
    void bothFeatureAndSpellEffectSetIsBadRequest() {
        Character pc = character("Both Pip", player.getId());
        CharacterClass cls = characterClass("Both Class");
        Feature feature = feature(cls, "Both Feature", RegainAt.SHORT_REST);
        SpellEffect effect = spellEffect(RegainAt.SHORT_REST);
        flushAndClear();

        ResponseEntity<?> response = service.setUseState(campaign.getId(), player.getId(), pc.getId(),
                useState(feature.getId(), effect.getId(), null, 1));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat((Map<String, Object>) response.getBody())
                .containsEntry("message", "exactly one of featureId and spellEffectId must be set");
    }

    @Test
    void usedNullIsBadRequest() {
        Character pc = character("Null Used Pip", player.getId());
        CharacterClass cls = characterClass("Null Used Class");
        Feature feature = feature(cls, "Feature", RegainAt.SHORT_REST);
        flushAndClear();

        ResponseEntity<?> response = service.setUseState(campaign.getId(), player.getId(), pc.getId(),
                useState(feature.getId(), null, null, null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat((Map<String, Object>) response.getBody())
                .containsEntry("message", "used must be zero or a positive integer");
    }

    @Test
    void usedNegativeIsBadRequest() {
        Character pc = character("Negative Used Pip", player.getId());
        CharacterClass cls = characterClass("Negative Used Class");
        Feature feature = feature(cls, "Feature", RegainAt.SHORT_REST);
        flushAndClear();

        ResponseEntity<?> response = service.setUseState(campaign.getId(), player.getId(), pc.getId(),
                useState(feature.getId(), null, null, -1));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat((Map<String, Object>) response.getBody())
                .containsEntry("message", "used must be zero or a positive integer");
    }

    @Test
    void unknownFeatureIdIs404() {
        Character pc = character("Unknown Feature Pip", player.getId());
        flushAndClear();

        ResponseEntity<?> response = service.setUseState(campaign.getId(), player.getId(), pc.getId(),
                useState(999999L, null, null, 1));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void unknownSpellEffectIdIs404() {
        Character pc = character("Unknown Effect Pip", player.getId());
        flushAndClear();

        ResponseEntity<?> response = service.setUseState(campaign.getId(), player.getId(), pc.getId(),
                useState(null, 999999L, null, 1));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void unknownCharacterFeatIdIs404() {
        Character pc = character("Unknown Feat Pip", player.getId());
        CharacterClass cls = characterClass("Unknown Feat Class");
        Feature feature = feature(cls, "Feature", RegainAt.SHORT_REST);
        flushAndClear();

        ResponseEntity<?> response = service.setUseState(campaign.getId(), player.getId(), pc.getId(),
                useState(feature.getId(), null, 999999L, 1));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void characterFeatBelongingToAnotherCharacterIsBadRequest() {
        Character pc = character("Feat Owner Pip", player.getId());
        Character otherPc = character("Other Pip", player.getId());
        CharacterClass cls = characterClass("Feat Owner Class");
        Feature feature = feature(cls, "Feature", RegainAt.SHORT_REST);
        CharacterFeat foreignFeat = characterFeat(otherPc, "Foreign Feat", 0);
        flushAndClear();

        ResponseEntity<?> response = service.setUseState(campaign.getId(), player.getId(), pc.getId(),
                useState(feature.getId(), null, foreignFeat.getId(), 1));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat((Map<String, Object>) response.getBody())
                .containsEntry("message", "characterFeatId does not belong to this character");
    }

    // --- rest ----------------------------------------------------------------

    @Test
    void longRestClearsShortAndLongButNotDawnOrNever() {
        Character pc = character("Long Rest Pip", player.getId());
        CharacterClass cls = characterClass("Long Rest Class");
        Feature shortFeature = feature(cls, "Short Feature", RegainAt.SHORT_REST);
        Feature longFeature = feature(cls, "Long Feature", RegainAt.LONG_REST);
        Feature dawnFeature = feature(cls, "Dawn Feature", RegainAt.DAWN);
        Feature neverFeature = feature(cls, "Never Feature", RegainAt.NEVER);
        flushAndClear();

        service.setUseState(campaign.getId(), player.getId(), pc.getId(), useState(shortFeature.getId(), null, null, 1));
        service.setUseState(campaign.getId(), player.getId(), pc.getId(), useState(longFeature.getId(), null, null, 1));
        service.setUseState(campaign.getId(), player.getId(), pc.getId(), useState(dawnFeature.getId(), null, null, 1));
        service.setUseState(campaign.getId(), player.getId(), pc.getId(), useState(neverFeature.getId(), null, null, 1));
        flushAndClear();

        ResponseEntity<?> response = service.rest(campaign.getId(), player.getId(), pc.getId(), rest(RegainAt.LONG_REST));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((Map<String, Object>) response.getBody()).containsEntry("cleared", 2);

        flushAndClear();
        List<Feature> remaining = characterUseStateRepository.findByCharacter_Id(pc.getId()).stream()
                .map(CharacterUseState::getFeature)
                .toList();
        assertThat(remaining).extracting(Feature::getId)
                .containsExactlyInAnyOrder(dawnFeature.getId(), neverFeature.getId());
    }

    @Test
    void shortRestClearsOnlyShort() {
        Character pc = character("Short Rest Pip", player.getId());
        CharacterClass cls = characterClass("Short Rest Class");
        Feature shortFeature = feature(cls, "Short Feature", RegainAt.SHORT_REST);
        Feature longFeature = feature(cls, "Long Feature", RegainAt.LONG_REST);
        flushAndClear();

        service.setUseState(campaign.getId(), player.getId(), pc.getId(), useState(shortFeature.getId(), null, null, 1));
        service.setUseState(campaign.getId(), player.getId(), pc.getId(), useState(longFeature.getId(), null, null, 1));
        flushAndClear();

        ResponseEntity<?> response = service.rest(campaign.getId(), player.getId(), pc.getId(), rest(RegainAt.SHORT_REST));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((Map<String, Object>) response.getBody()).containsEntry("cleared", 1);

        flushAndClear();
        List<Feature> remaining = characterUseStateRepository.findByCharacter_Id(pc.getId()).stream()
                .map(CharacterUseState::getFeature)
                .toList();
        assertThat(remaining).extracting(Feature::getId).containsExactly(longFeature.getId());
    }

    @Test
    void dawnRestClearsOnlyDawn() {
        Character pc = character("Dawn Rest Pip", player.getId());
        CharacterClass cls = characterClass("Dawn Rest Class");
        Feature dawnFeature = feature(cls, "Dawn Feature", RegainAt.DAWN);
        Feature longFeature = feature(cls, "Long Feature", RegainAt.LONG_REST);
        flushAndClear();

        service.setUseState(campaign.getId(), player.getId(), pc.getId(), useState(dawnFeature.getId(), null, null, 1));
        service.setUseState(campaign.getId(), player.getId(), pc.getId(), useState(longFeature.getId(), null, null, 1));
        flushAndClear();

        ResponseEntity<?> response = service.rest(campaign.getId(), player.getId(), pc.getId(), rest(RegainAt.DAWN));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((Map<String, Object>) response.getBody()).containsEntry("cleared", 1);

        flushAndClear();
        List<Feature> remaining = characterUseStateRepository.findByCharacter_Id(pc.getId()).stream()
                .map(CharacterUseState::getFeature)
                .toList();
        assertThat(remaining).extracting(Feature::getId).containsExactly(longFeature.getId());
    }

    @Test
    void restClearsSpellEffectCountersToo() {
        Character pc = character("Spell Rest Pip", player.getId());
        SpellEffect shortEffect = spellEffect(RegainAt.SHORT_REST);
        flushAndClear();

        service.setUseState(campaign.getId(), player.getId(), pc.getId(), useState(null, shortEffect.getId(), null, 1));
        flushAndClear();

        ResponseEntity<?> response = service.rest(campaign.getId(), player.getId(), pc.getId(), rest(RegainAt.SHORT_REST));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((Map<String, Object>) response.getBody()).containsEntry("cleared", 1);
        flushAndClear();
        assertThat(characterUseStateRepository.findByCharacter_Id(pc.getId())).isEmpty();
    }

    @Test
    void neverAsRestTypeIsBadRequest() {
        Character pc = character("Never Rest Pip", player.getId());
        flushAndClear();

        ResponseEntity<?> response = service.rest(campaign.getId(), player.getId(), pc.getId(), rest(RegainAt.NEVER));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat((Map<String, Object>) response.getBody())
                .containsEntry("message", "restType must be SHORT_REST, LONG_REST or DAWN");
    }

    @Test
    void nullRestTypeIsBadRequest() {
        Character pc = character("Null Rest Pip", player.getId());
        flushAndClear();

        ResponseEntity<?> response = service.rest(campaign.getId(), player.getId(), pc.getId(), rest(null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat((Map<String, Object>) response.getBody())
                .containsEntry("message", "restType must be SHORT_REST, LONG_REST or DAWN");
    }

    // --- authorization ---------------------------------------------------------

    @Test
    void dmCanSetUseStateForAnyCharacter() {
        Character pc = character("DM Write Pip", player.getId());
        CharacterClass cls = characterClass("DM Write Class");
        Feature feature = feature(cls, "Feature", RegainAt.SHORT_REST);
        flushAndClear();

        ResponseEntity<?> response = service.setUseState(campaign.getId(), dm.getId(), pc.getId(),
                useState(feature.getId(), null, null, 1));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void nonOwnerNonDmMemberIsForbiddenToSetUseState() {
        User otherMember = entityManager.persist(
                new User(null, "Other Member", "other-member@use-state.invalid", null, null, true, null));
        campaign.getUsers().add(otherMember);
        entityManager.persist(campaign);
        Character pc = character("Forbidden Write Pip", player.getId());
        CharacterClass cls = characterClass("Forbidden Write Class");
        Feature feature = feature(cls, "Feature", RegainAt.SHORT_REST);
        flushAndClear();

        ResponseEntity<?> response = service.setUseState(campaign.getId(), otherMember.getId(), pc.getId(),
                useState(feature.getId(), null, null, 1));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void outsiderIsForbiddenToSetUseState() {
        Character pc = character("Outsider Write Pip", player.getId());
        CharacterClass cls = characterClass("Outsider Write Class");
        Feature feature = feature(cls, "Feature", RegainAt.SHORT_REST);
        flushAndClear();

        ResponseEntity<?> response = service.setUseState(campaign.getId(), outsider.getId(), pc.getId(),
                useState(feature.getId(), null, null, 1));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void outsiderIsForbiddenToRest() {
        Character pc = character("Outsider Rest Pip", player.getId());
        flushAndClear();

        ResponseEntity<?> response = service.rest(campaign.getId(), outsider.getId(), pc.getId(), rest(RegainAt.SHORT_REST));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void unknownCampaignIs404() {
        ResponseEntity<?> response = service.setUseState(999999L, player.getId(), 1L, useState(1L, null, null, 1));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void characterFromAnotherCampaignIs404() {
        Campaign otherCampaign = entityManager.persist(new Campaign("Other Campaign", "code-other-use-state",
                new ArrayList<>(List.of(dm)), dm, Collections.emptyList(),
                new SettingsEntity(null, "Other Campaign", false)));
        Character otherCharacter = new Character();
        otherCharacter.setCampaignId(otherCampaign.getId());
        otherCharacter.setOwnerId(player.getId());
        otherCharacter.setName("Other Campaign Pip");
        entityManager.persist(otherCharacter);
        flushAndClear();

        ResponseEntity<?> response = service.setUseState(campaign.getId(), player.getId(), otherCharacter.getId(),
                useState(1L, null, null, 1));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
