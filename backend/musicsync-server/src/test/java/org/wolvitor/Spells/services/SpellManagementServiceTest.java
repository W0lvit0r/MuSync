package org.wolvitor.Spells.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.wolvitor.CharacterSheet.repos.CharacterFeatPickRepository;
import org.wolvitor.CharacterSheet.repos.CharacterPickRepository;
import org.wolvitor.CharacterSheet.repos.CharacterSpellRepository;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Classes.repos.SpellEffectRepository;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.entities.SpellUpcastRow;
import org.wolvitor.Spells.repos.SpellListRepository;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.User;
import org.wolvitor.common.repos.CampaignRepository;
import org.wolvitor.dtos.PageDTO;
import org.wolvitor.dtos.Spells.SpellDTO;
import org.wolvitor.dtos.Spells.SpellDamageDTO;
import org.wolvitor.dtos.Spells.SpellRequestDTO;
import org.wolvitor.dtos.Spells.SpellSummaryDTO;
import org.wolvitor.dtos.Spells.SpellUpcastRowDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.DamageTypes;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellSchool;
import org.wolvitor.enums.ValueSource;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SpellManagementServiceTest {

    @Mock
    private SpellRepository spellRepository;
    @Mock
    private CampaignRepository campaignRepository;
    @Mock
    private SpellListRepository spellListRepository;
    @Mock
    private CharacterSpellRepository characterSpellRepository;
    @Mock
    private SpellEffectRepository spellEffectRepository;
    @Mock
    private CharacterFeatPickRepository characterFeatPickRepository;
    @Mock
    private CharacterPickRepository characterPickRepository;

    // Spring Boot's own ObjectMapper is what actually deserializes an
    // incoming request body; a hand-built ObjectMapper here would let a bug
    // in field-initializer-vs-absent-key handling hide behind test setup
    // that doesn't match production wiring.
    private final ObjectMapper objectMapper = Jackson2ObjectMapperBuilder.json().build();

    private SpellManagementService service() {
        return new SpellManagementService(spellRepository, campaignRepository,
                spellListRepository, characterSpellRepository, spellEffectRepository, characterFeatPickRepository,
                characterPickRepository);
    }

    private Campaign campaignWithOwner(long ownerId) {
        User owner = new User(ownerId, "DM", "dm@example.invalid", null, null, true, null, null);
        return new Campaign(1L, "Test Campaign", "code", Collections.singletonList(owner), owner, Collections.emptyList(), null);
    }

    // Deliberately leaves damages, attackRoll and saveAbility unset: that is
    // the actual shape buildSpellRequest (src/pages/DmSpace/Spells/spellForm.ts)
    // sends today (verified field list: name, level, school, castingTime,
    // castingTimeAmount, rangeType, rangeFeet, areaOfEffectShape,
    // areaOfEffectSize, areaOfEffectSize2, verbalComponent, somaticComponent,
    // materialComponent, materialDescription, concentration, ritual,
    // duration, durationUnit, description, higherLevelDescription -- 20
    // keys, no more). Tests that need damages/attackRoll/saveAbility present
    // opt in explicitly via the setters afterwards.
    private SpellRequestDTO fireballRequest() {
        SpellRequestDTO request = new SpellRequestDTO();
        request.setName("Fireball");
        request.setLevel(3);
        request.setSchool(SpellSchool.EVOCATION);
        request.setCastingTime(CastingTime.ACTION);
        request.setCastingTimeAmount(1);
        request.setRangeType(RangeType.RANGED);
        request.setRangeFeet(150);
        request.setAreaOfEffectShape(AreaOfEffectShape.SPHERE);
        request.setAreaOfEffectSize(20);
        request.setAreaOfEffectSize2(null);
        request.setVerbalComponent(true);
        request.setSomaticComponent(true);
        request.setMaterialComponent(true);
        request.setMaterialDescription("A tiny ball of bat guano and sulfur.");
        request.setConcentration(false);
        request.setRitual(false);
        request.setDuration(0);
        request.setDurationUnit(DurationUnit.INSTANTANEOUS);
        request.setDescription("A bright streak...");
        request.setHigherLevelDescription("");
        return request;
    }

    private Spell savedFireball(Long campaignId) {
        return new Spell(5L, campaignId, "Fireball", 3, SpellSchool.EVOCATION, CastingTime.ACTION, 1,
                RangeType.RANGED, 150, AreaOfEffectShape.SPHERE, 20, null, true, true, true,
                "A tiny ball of bat guano and sulfur.", false, false, 0, DurationUnit.INSTANTANEOUS,
                "A bright streak...", "");
    }

    @Test
    void searchSpellsCampaignNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = service().searchSpells(1L, 99L, null, null, null, 0, 20);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void searchSpellsByNonMemberIsForbidden() {
        // campaignWithOwner's users list holds only the owner (99L), so 5L is
        // authenticated but not a member of this campaign.
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().searchSpells(1L, 5L, null, null, null, 0, 20);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(spellRepository, never()).findAll(ArgumentMatchers.<Specification<Spell>>any(), any(Pageable.class));
    }

    @Test
    void searchSpellsRejectsNegativePage() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().searchSpells(1L, 99L, null, null, null, -1, 20);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(spellRepository, never()).findAll(ArgumentMatchers.<Specification<Spell>>any(), any(Pageable.class));
    }

    @Test
    void searchSpellsRejectsSizeOutsideBounds() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        assertThat(service().searchSpells(1L, 99L, null, null, null, 0, 0).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(service().searchSpells(1L, 99L, null, null, null, 0, 101).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        verify(spellRepository, never()).findAll(ArgumentMatchers.<Specification<Spell>>any(), any(Pageable.class));
    }

    @Test
    void searchSpellsReturnsPageWithSortedPageable() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        when(spellRepository.findAll(ArgumentMatchers.<Specification<Spell>>any(), pageableCaptor.capture()))
                .thenAnswer(invocation -> new PageImpl<>(List.of(savedFireball(null)),
                        invocation.getArgument(1), 41));

        ResponseEntity<?> response = service().searchSpells(1L, 99L, "fire", 3, SpellSchool.EVOCATION, 2, 20);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Pageable pageable = pageableCaptor.getValue();
        assertThat(pageable.getPageNumber()).isEqualTo(2);
        assertThat(pageable.getPageSize()).isEqualTo(20);
        assertThat(pageable.getSort()).isEqualTo(SpellManagementService.SPELL_ORDER);
        assertThat(pageable.getSort()).isEqualTo(
                Sort.by(Sort.Order.asc("level"), Sort.Order.asc("name").ignoreCase(), Sort.Order.asc("id")));

        @SuppressWarnings("unchecked")
        PageDTO<SpellDTO> body = (PageDTO<SpellDTO>) response.getBody();
        assertThat(body.getContent()).extracting(SpellDTO::getName).containsExactly("Fireball");
        assertThat(body.getPage()).isEqualTo(2);
        assertThat(body.getSize()).isEqualTo(20);
        assertThat(body.getTotalElements()).isEqualTo(41);
        assertThat(body.getTotalPages()).isEqualTo(3);
    }

    @Test
    void getSpellSummariesCampaignNotFoundIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.empty());

        ResponseEntity<?> response = service().getSpellSummaries(1L, 99L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void getSpellSummariesByNonMemberIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().getSpellSummaries(1L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(spellRepository, never()).findByCampaignIdIsNullOrCampaignId(any(), any());
    }

    @Test
    void getSpellSummariesReturnsSlimSortedRows() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellRepository.findByCampaignIdIsNullOrCampaignId(1L, SpellManagementService.SPELL_ORDER))
                .thenReturn(List.of(savedFireball(null)));

        ResponseEntity<?> response = service().getSpellSummaries(1L, 99L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        @SuppressWarnings("unchecked")
        List<SpellSummaryDTO> body = (List<SpellSummaryDTO>) response.getBody();
        assertThat(body).hasSize(1);
        assertThat(body.get(0).getId()).isEqualTo(5L);
        assertThat(body.get(0).getCampaignId()).isNull();
        assertThat(body.get(0).getName()).isEqualTo("Fireball");
        assertThat(body.get(0).getLevel()).isEqualTo(3);
    }

    @Test
    void createSpellByNonDmIsForbidden() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));

        ResponseEntity<?> response = service().createSpell(1L, 5L, fireballRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void createSpellDuplicateNameInCampaignIsConflict() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellRepository.existsByCampaignIdAndNameIgnoreCase(1L, "Fireball")).thenReturn(true);

        ResponseEntity<?> response = service().createSpell(1L, 99L, fireballRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void createSpellSavesAsHomebrewScopedToCampaign() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellRepository.existsByCampaignIdAndNameIgnoreCase(1L, "Fireball")).thenReturn(false);
        when(spellRepository.save(any())).thenReturn(savedFireball(1L));

        ResponseEntity<?> response = service().createSpell(1L, 99L, fireballRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        verify(spellRepository).save(argThat(spell -> spell.getCampaignId().equals(1L) && spell.getName().equals("Fireball")));
    }

    @Test
    void deleteSpellNotBelongingToCampaignIs404() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellRepository.findById(5L)).thenReturn(Optional.of(savedFireball(2L)));

        ResponseEntity<?> response = service().deleteSpell(1L, 99L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void deleteSpellByDmRemovesHomebrewSpell() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        // Spell has no equals()/hashCode() override (identity equality, same as
        // every other entity in this codebase), so the stubbed instance must be
        // the exact same object passed to verify() -- matching the convention
        // used by ClassManagementServiceTest, SongRequestServiceTest, etc.
        Spell existing = savedFireball(1L);
        when(spellRepository.findById(5L)).thenReturn(Optional.of(existing));

        ResponseEntity<?> response = service().deleteSpell(1L, 99L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(spellRepository).delete(existing);
    }

    @Test
    void deleteSpellReferencedBySpellListIsConflict() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellRepository.findById(5L)).thenReturn(Optional.of(savedFireball(1L)));
        when(spellListRepository.existsBySpells_Id(5L)).thenReturn(true);

        ResponseEntity<?> response = service().deleteSpell(1L, 99L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        verify(spellRepository, never()).delete(any(Spell.class));
    }

    @Test
    void deleteSpellKnownByACharacterIsConflict() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellRepository.findById(5L)).thenReturn(Optional.of(savedFireball(1L)));
        when(spellListRepository.existsBySpells_Id(5L)).thenReturn(false);
        when(characterSpellRepository.existsBySpell_Id(5L)).thenReturn(true);

        ResponseEntity<?> response = service().deleteSpell(1L, 99L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        verify(spellRepository, never()).delete(any(Spell.class));
    }

    @Test
    void deleteSpellReferencedByAClassPassiveEffectIsConflict() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellRepository.findById(5L)).thenReturn(Optional.of(savedFireball(1L)));
        when(spellListRepository.existsBySpells_Id(5L)).thenReturn(false);
        when(characterSpellRepository.existsBySpell_Id(5L)).thenReturn(false);
        when(spellEffectRepository.existsBySpell_Id(5L)).thenReturn(true);

        ResponseEntity<?> response = service().deleteSpell(1L, 99L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        verify(spellRepository, never()).delete(any(Spell.class));
    }

    @Test
    void deleteSpellPickedByAFeatIsConflict() { // feats D20
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellRepository.findById(5L)).thenReturn(Optional.of(savedFireball(1L)));
        when(spellListRepository.existsBySpells_Id(5L)).thenReturn(false);
        when(characterSpellRepository.existsBySpell_Id(5L)).thenReturn(false);
        when(spellEffectRepository.existsBySpell_Id(5L)).thenReturn(false);
        when(characterFeatPickRepository.existsBySpell_Id(5L)).thenReturn(true);

        ResponseEntity<?> response = service().deleteSpell(1L, 99L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        verify(spellRepository, never()).delete(any(Spell.class));
    }

    @Test
    void spellPickedThroughAClassChoiceBlocksDeletion() { // B3a S16
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellRepository.findById(5L)).thenReturn(Optional.of(savedFireball(1L)));
        when(spellListRepository.existsBySpells_Id(5L)).thenReturn(false);
        when(characterSpellRepository.existsBySpell_Id(5L)).thenReturn(false);
        when(spellEffectRepository.existsBySpell_Id(5L)).thenReturn(false);
        when(characterFeatPickRepository.existsBySpell_Id(5L)).thenReturn(false);
        when(characterPickRepository.existsBySpell_Id(5L)).thenReturn(true);

        ResponseEntity<?> response = service().deleteSpell(1L, 99L, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isEqualTo(java.util.Map.of("message",
                "this spell is still picked by one or more characters"));
        verify(spellRepository, never()).delete(any(Spell.class));
    }

    private SpellDamageDTO damageRow(DamageDie die, int amount, DamageTypes type) {
        SpellDamageDTO row = new SpellDamageDTO();
        row.setDie(die);
        row.setAmount(amount);
        row.setDamageType(type);
        return row;
    }

    @Test
    void createSpellWritesDamageRowsWithSpellAsOwner() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellRepository.existsByCampaignIdAndNameIgnoreCase(1L, "Fireball")).thenReturn(false);
        when(spellRepository.save(any())).thenReturn(savedFireball(1L));
        SpellRequestDTO request = fireballRequest();
        request.setDamages(List.of(damageRow(DamageDie.D6, 8, DamageTypes.FIRE)));

        service().createSpell(1L, 99L, request);

        ArgumentCaptor<Spell> savedSpell = ArgumentCaptor.forClass(Spell.class);
        verify(spellRepository).save(savedSpell.capture());
        Spell saved = savedSpell.getValue();
        assertThat(saved.getDamages()).hasSize(1);
        Damage damage = saved.getDamages().get(0);
        assertThat(damage.getSpell()).isSameAs(saved);
        assertThat(damage.getDamageType()).isEqualTo(DamageTypes.FIRE);
        assertThat(damage.getDie()).isEqualTo(DamageDie.D6);
        assertThat(damage.getAmount()).isEqualTo(8);
    }

    @Test
    void createSpellDefaultsValueSourceAndCastQuantityWhenDtoLeavesThemNull() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellRepository.existsByCampaignIdAndNameIgnoreCase(1L, "Fireball")).thenReturn(false);
        when(spellRepository.save(any())).thenReturn(savedFireball(1L));
        SpellDamageDTO row = damageRow(DamageDie.D6, 8, DamageTypes.FIRE);
        // valueSource and castQuantity deliberately left null.
        SpellRequestDTO request = fireballRequest();
        request.setDamages(List.of(row));

        service().createSpell(1L, 99L, request);

        ArgumentCaptor<Spell> savedSpell = ArgumentCaptor.forClass(Spell.class);
        verify(spellRepository).save(savedSpell.capture());
        Damage damage = savedSpell.getValue().getDamages().get(0);
        assertThat(damage.getValueSource()).isEqualTo(ValueSource.FLAT);
        assertThat(damage.getCastQuantity()).isEqualTo(1);
    }

    @Test
    void createSpellRoundTripsAttackRollAndSaveAbility() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellRepository.existsByCampaignIdAndNameIgnoreCase(1L, "Fireball")).thenReturn(false);
        when(spellRepository.save(any())).thenReturn(savedFireball(1L));
        SpellRequestDTO request = fireballRequest();
        request.setAttackRoll(true);
        request.setSaveAbility(Optional.of(Ability.DEX));

        service().createSpell(1L, 99L, request);

        ArgumentCaptor<Spell> savedSpell = ArgumentCaptor.forClass(Spell.class);
        verify(spellRepository).save(savedSpell.capture());
        Spell saved = savedSpell.getValue();
        assertThat(saved.isAttackRoll()).isTrue();
        assertThat(saved.getSaveAbility()).isEqualTo(Ability.DEX);
    }

    @Test
    void updateSpellReplacesDamageRowsRatherThanAppending() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Spell existing = savedFireball(1L);
        Damage stale = new Damage();
        stale.setSpell(existing);
        stale.setDie(DamageDie.D4);
        stale.setDamageType(DamageTypes.COLD);
        existing.getDamages().add(stale);
        List<Damage> damagesCollection = existing.getDamages();
        when(spellRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(spellRepository.save(existing)).thenReturn(existing);
        SpellRequestDTO request = fireballRequest();
        request.setDamages(List.of(damageRow(DamageDie.D6, 8, DamageTypes.FIRE)));

        ResponseEntity<?> response = service().updateSpell(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        // The collection is cleared in place (orphanRemoval requires it), not
        // reassigned -- same List instance, new contents.
        assertThat(existing.getDamages()).isSameAs(damagesCollection);
        assertThat(existing.getDamages()).hasSize(1);
        assertThat(existing.getDamages()).doesNotContain(stale);
        Damage replacement = existing.getDamages().get(0);
        assertThat(replacement.getDamageType()).isEqualTo(DamageTypes.FIRE);
        assertThat(replacement.getSpell()).isSameAs(existing);
    }

    // This is the payload buildSpellRequest (src/pages/DmSpace/Spells/spellForm.ts)
    // actually sends: exactly its 20 known fields, listed explicitly, and
    // nothing else -- no "damages" key (that field predates it), no
    // "attackRoll" key, no "saveAbility" key (neither is wired up on the
    // frontend yet). Deserializing through the real ObjectMapper (not a
    // hand-built request object) is what makes this test catch the class of
    // bug a directly-constructed DTO would hide: a field initializer, or an
    // unboxed/unwrapped type, makes an absent key indistinguishable from an
    // explicit "empty"/"false"/"null" once Jackson is done, unless the DTO
    // stops relying on it. Getting this fixture's key list exactly right
    // matters: an extra injected key here would hide exactly the gap this
    // test exists to catch.
    @Test
    void updateSpellWithFrontendShapedPayloadOmittingDamagesAttackRollAndSaveAbilityLeavesThemUnchanged() throws Exception {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Spell existing = savedFireball(1L);
        Damage keeper = new Damage();
        keeper.setSpell(existing);
        keeper.setDie(DamageDie.D6);
        keeper.setAmount(8);
        keeper.setDamageType(DamageTypes.FIRE);
        existing.getDamages().add(keeper);
        existing.setAttackRoll(true);
        existing.setSaveAbility(Ability.DEX);
        when(spellRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(spellRepository.save(existing)).thenReturn(existing);

        // Exactly buildSpellRequest's 20 keys. No damages, attackRoll or
        // saveAbility key at all.
        String frontendShapedPayload = "{"
                + "\"name\":\"Fireball\","
                + "\"level\":3,"
                + "\"school\":\"EVOCATION\","
                + "\"castingTime\":\"ACTION\","
                + "\"castingTimeAmount\":1,"
                + "\"rangeType\":\"RANGED\","
                + "\"rangeFeet\":150,"
                + "\"areaOfEffectShape\":\"SPHERE\","
                + "\"areaOfEffectSize\":20,"
                + "\"areaOfEffectSize2\":null,"
                + "\"verbalComponent\":true,"
                + "\"somaticComponent\":true,"
                + "\"materialComponent\":true,"
                + "\"materialDescription\":\"A tiny ball of bat guano and sulfur.\","
                + "\"concentration\":false,"
                + "\"ritual\":false,"
                + "\"duration\":0,"
                + "\"durationUnit\":\"INSTANTANEOUS\","
                + "\"description\":\"A bright streak...\","
                + "\"higherLevelDescription\":\"\""
                + "}";
        SpellRequestDTO request = objectMapper.readValue(frontendShapedPayload, SpellRequestDTO.class);

        ResponseEntity<?> response = service().updateSpell(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(existing.getDamages()).containsExactly(keeper);
        assertThat(existing.isAttackRoll()).isTrue();
        assertThat(existing.getSaveAbility()).isEqualTo(Ability.DEX);
    }

    @Test
    void updateSpellWithExplicitEmptyDamagesListClearsExistingDamageRows() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Spell existing = savedFireball(1L);
        Damage stale = new Damage();
        stale.setSpell(existing);
        stale.setDie(DamageDie.D4);
        stale.setDamageType(DamageTypes.COLD);
        existing.getDamages().add(stale);
        when(spellRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(spellRepository.save(existing)).thenReturn(existing);
        SpellRequestDTO request = fireballRequest();
        // Explicitly empty, as opposed to omitted -- this must still clear.
        request.setDamages(List.of());

        ResponseEntity<?> response = service().updateSpell(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(existing.getDamages()).isEmpty();
    }

    @Test
    void updateSpellWithNullAttackRollAndSaveAbilityInRequestLeavesExistingValuesUnchanged() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Spell existing = savedFireball(1L);
        existing.setAttackRoll(true);
        existing.setSaveAbility(Ability.DEX);
        when(spellRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(spellRepository.save(existing)).thenReturn(existing);
        // fireballRequest() leaves attackRoll/saveAbility unset, matching
        // buildSpellRequest's real shape.
        SpellRequestDTO request = fireballRequest();

        ResponseEntity<?> response = service().updateSpell(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(existing.isAttackRoll()).isTrue();
        assertThat(existing.getSaveAbility()).isEqualTo(Ability.DEX);
    }

    // A DM must still be able to turn an attack spell into a non-attack
    // spell -- explicit false is a real, intentional value, not just the
    // unboxed default, and must still be applied.
    @Test
    void updateSpellWithExplicitFalseAttackRollTurnsOffAttackRoll() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Spell existing = savedFireball(1L);
        existing.setAttackRoll(true);
        when(spellRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(spellRepository.save(existing)).thenReturn(existing);
        SpellRequestDTO request = fireballRequest();
        request.setAttackRoll(false);

        ResponseEntity<?> response = service().updateSpell(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(existing.isAttackRoll()).isFalse();
    }

    // Explicit null is the "this spell now requires no saving throw" value,
    // distinct from "the caller didn't send this field" -- must still clear.
    @Test
    void updateSpellWithExplicitlyClearedSaveAbilityRemovesTheSavingThrow() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Spell existing = savedFireball(1L);
        existing.setSaveAbility(Ability.DEX);
        when(spellRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(spellRepository.save(existing)).thenReturn(existing);
        SpellRequestDTO request = fireballRequest();
        request.setSaveAbility(Optional.empty());

        ResponseEntity<?> response = service().updateSpell(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(existing.getSaveAbility()).isNull();
    }

    private SpellUpcastRowDTO upcastRow(Integer level) {
        SpellUpcastRowDTO row = new SpellUpcastRowDTO();
        row.setLevel(level);
        row.setDieAmount(9);
        return row;
    }

    // Two rows at the same level would violate the spell_upcast_rows
    // (spell_id, level) unique constraint if they ever reached save() --
    // rejected before that, as a 400, not left to blow up as a 500.
    @Test
    void createSpellWithDuplicateUpcastRowLevelsIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        SpellRequestDTO request = fireballRequest();
        request.setUpcastRows(List.of(upcastRow(4), upcastRow(4)));

        ResponseEntity<?> response = service().createSpell(1L, 99L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(spellRepository, never()).save(any());
    }

    // SpellUpcastRow.level is a primitive int, unlike the boxed
    // SpellUpcastRowDTO.level -- a null here would NPE unboxing inside
    // addUpcastRows if it ever got that far. Rejected before that instead.
    @Test
    void createSpellWithNullUpcastRowLevelIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        SpellRequestDTO request = fireballRequest();
        request.setUpcastRows(List.of(upcastRow(null)));

        ResponseEntity<?> response = service().createSpell(1L, 99L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(spellRepository, never()).save(any());
    }

    // upcastRowsError runs before findHomebrewInCampaign even looks the spell
    // up (see updateSpell), so on correct code this stub is never consulted
    // -- verify(never()).findById(any()) below is what actually proves the
    // short-circuit, and is load-bearing. The stub is lenient() rather than
    // omitted so that the getUpcastRows() assertion isn't inert: if the
    // ordering ever regressed to fetch-then-validate (exactly the shape this
    // task's review flagged as easy to ship), updateSpell would receive this
    // real, mutable `existing` and the assertion would catch the collection
    // being cleared before the request was rejected.
    @Test
    void updateSpellWithDuplicateUpcastRowLevelsIsBadRequestAndLeavesStoredRowsUnchanged() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Spell existing = savedFireball(1L);
        SpellUpcastRow keeper = new SpellUpcastRow();
        keeper.setSpell(existing);
        keeper.setLevel(4);
        keeper.setDieAmount(9);
        existing.getUpcastRows().add(keeper);
        lenient().when(spellRepository.findById(5L)).thenReturn(Optional.of(existing));
        SpellRequestDTO request = fireballRequest();
        request.setUpcastRows(List.of(upcastRow(6), upcastRow(6)));

        ResponseEntity<?> response = service().updateSpell(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(existing.getUpcastRows()).containsExactly(keeper);
        verify(spellRepository, never()).findById(any());
        verify(spellRepository, never()).save(any());
    }

    // Same reasoning as the duplicate-level sibling above.
    @Test
    void updateSpellWithNullUpcastRowLevelIsBadRequestAndLeavesStoredRowsUnchanged() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Spell existing = savedFireball(1L);
        SpellUpcastRow keeper = new SpellUpcastRow();
        keeper.setSpell(existing);
        keeper.setLevel(4);
        keeper.setDieAmount(9);
        existing.getUpcastRows().add(keeper);
        lenient().when(spellRepository.findById(5L)).thenReturn(Optional.of(existing));
        SpellRequestDTO request = fireballRequest();
        request.setUpcastRows(List.of(upcastRow(null)));

        ResponseEntity<?> response = service().updateSpell(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(existing.getUpcastRows()).containsExactly(keeper);
        verify(spellRepository, never()).findById(any());
        verify(spellRepository, never()).save(any());
    }

    // --- upcast row range -------------------------------------------------
    //
    // fireballRequest() is level 3, a levelled spell, so its legal slot
    // range is spellLevel + 1 .. 9, i.e. 4-9.

    // Test 1: the legal slot range's own endpoints are legal, not
    // off-by-one excluded.
    @Test
    void createSpellWithUpcastRowAtMinimumAndMaximumOfSlotRangeIsAccepted() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellRepository.existsByCampaignIdAndNameIgnoreCase(1L, "Fireball")).thenReturn(false);
        when(spellRepository.save(any())).thenReturn(savedFireball(1L));
        SpellRequestDTO request = fireballRequest();
        request.setUpcastRows(List.of(upcastRow(4), upcastRow(9)));

        ResponseEntity<?> response = service().createSpell(1L, 99L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    // Test 2: a row at the spell's own level (3) is not a valid upcast slot
    // -- the spell already uses its base there -- and a row above 9 exceeds
    // the highest spell slot in the game.
    @Test
    void createSpellWithUpcastRowAtOwnLevelOrAboveNineIsBadRequest() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        SpellRequestDTO ownLevelRequest = fireballRequest();
        ownLevelRequest.setUpcastRows(List.of(upcastRow(3)));

        assertThat(service().createSpell(1L, 99L, ownLevelRequest).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        SpellRequestDTO aboveNineRequest = fireballRequest();
        aboveNineRequest.setUpcastRows(List.of(upcastRow(10)));

        assertThat(service().createSpell(1L, 99L, aboveNineRequest).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        verify(spellRepository, never()).save(any());
    }

    // Test 3: a cantrip's rows are keyed by CHARACTER level (2-20), a
    // different range than a levelled spell's slot-level rows entirely.
    @Test
    void createSpellCantripUpcastRowBoundsAreTwoToTwenty() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellRepository.existsByCampaignIdAndNameIgnoreCase(1L, "Fireball")).thenReturn(false);
        when(spellRepository.save(any())).thenReturn(savedFireball(1L));

        SpellRequestDTO acceptedRequest = fireballRequest();
        acceptedRequest.setLevel(0);
        acceptedRequest.setUpcastRows(List.of(upcastRow(2), upcastRow(20)));
        assertThat(service().createSpell(1L, 99L, acceptedRequest).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);

        SpellRequestDTO belowRangeRequest = fireballRequest();
        belowRangeRequest.setLevel(0);
        belowRangeRequest.setUpcastRows(List.of(upcastRow(1)));
        assertThat(service().createSpell(1L, 99L, belowRangeRequest).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        SpellRequestDTO aboveRangeRequest = fireballRequest();
        aboveRangeRequest.setLevel(0);
        aboveRangeRequest.setUpcastRows(List.of(upcastRow(21)));
        assertThat(service().createSpell(1L, 99L, aboveRangeRequest).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    // Test 4: a 9th-level spell's legal range (10..9) is empty -- it can't
    // be upcast at all -- so ANY row is rejected, but an empty list, which
    // means "no rows", is still legal and must not be confused with "any
    // row is illegal".
    @Test
    void createSpellNinthLevelWithAnyUpcastRowIsBadRequestButEmptyListIsAccepted() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        when(spellRepository.existsByCampaignIdAndNameIgnoreCase(1L, "Fireball")).thenReturn(false);
        when(spellRepository.save(any())).thenReturn(savedFireball(1L));

        SpellRequestDTO withRowRequest = fireballRequest();
        withRowRequest.setLevel(9);
        withRowRequest.setUpcastRows(List.of(upcastRow(9)));
        assertThat(service().createSpell(1L, 99L, withRowRequest).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        SpellRequestDTO emptyRowsRequest = fireballRequest();
        emptyRowsRequest.setLevel(9);
        emptyRowsRequest.setUpcastRows(List.of());
        assertThat(service().createSpell(1L, 99L, emptyRowsRequest).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
    }

    // Test 5: same shape as
    // updateSpellWithDuplicateUpcastRowLevelsIsBadRequestAndLeavesStoredRowsUnchanged
    // -- the repository stub must be reachable (lenient(), not omitted) so
    // the "rows unchanged" assertion actually exercises the object
    // updateSpell would have mutated had validation not short-circuited
    // first.
    @Test
    void updateSpellWithOutOfRangeUpcastRowIsBadRequestAndLeavesStoredRowsUnchanged() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Spell existing = savedFireball(1L);
        SpellUpcastRow keeper = new SpellUpcastRow();
        keeper.setSpell(existing);
        keeper.setLevel(4);
        keeper.setDieAmount(9);
        existing.getUpcastRows().add(keeper);
        lenient().when(spellRepository.findById(5L)).thenReturn(Optional.of(existing));
        SpellRequestDTO request = fireballRequest();
        request.setUpcastRows(List.of(upcastRow(12)));

        ResponseEntity<?> response = service().updateSpell(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(existing.getUpcastRows()).containsExactly(keeper);
        verify(spellRepository, never()).findById(any());
        verify(spellRepository, never()).save(any());
    }

    // Test 6: absent means unchanged. The request raises the spell from
    // level 3 to level 5, which would shrink the legal slot range to 6-9
    // and strand the stored level-4 row below it -- but upcastRows isn't in
    // this request at all, so nothing is validated and the update must
    // still succeed, leaving the (now out-of-range) stored row exactly as
    // it was. This is the out-of-scope gap the brief calls out: no
    // cross-check against stored rows happens here.
    @Test
    void updateSpellWithAbsentUpcastRowsIsAcceptedEvenWhenStoredRowsWouldBeOutOfRangeForTheNewLevel() {
        when(campaignRepository.findById(1L)).thenReturn(Optional.of(campaignWithOwner(99L)));
        Spell existing = savedFireball(1L);
        SpellUpcastRow strandable = new SpellUpcastRow();
        strandable.setSpell(existing);
        strandable.setLevel(4);
        strandable.setDieAmount(9);
        existing.getUpcastRows().add(strandable);
        when(spellRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(spellRepository.save(existing)).thenReturn(existing);
        SpellRequestDTO request = fireballRequest();
        request.setLevel(5);

        ResponseEntity<?> response = service().updateSpell(1L, 99L, 5L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(existing.getUpcastRows()).containsExactly(strandable);
    }
}
