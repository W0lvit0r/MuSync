package org.wolvitor.Classes.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.repos.CharacterClassEntryRepository;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.ConditionEffect;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.Classes.repos.SubclassRepository;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.Classes.ActionDTO;
import org.wolvitor.dtos.Classes.ActionRequestDTO;
import org.wolvitor.dtos.Classes.ConditionEffectRequestDTO;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.OptionRequestDTO;
import org.wolvitor.dtos.Classes.PassiveRequestDTO;
import org.wolvitor.dtos.Classes.PickCountRowDTO;
import org.wolvitor.dtos.Classes.SubclassDTO;
import org.wolvitor.dtos.Classes.SubclassGroupDTO;
import org.wolvitor.dtos.Classes.SubclassRequestDTO;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.CasterProgression;
import org.wolvitor.enums.ConditionEffectMode;
import org.wolvitor.enums.Conditions;
import org.wolvitor.enums.EffectType;
import org.wolvitor.enums.FeatureKind;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

// SubclassService: the DM subclass CRUD routes (Subclasses D8-D13, A2),
// built on SubclassCatalog's effective-set and name rules.
@DataJpaTest
@Import({SubclassService.class, SubclassCatalog.class, FeatureTreeOperations.class, ActionPassiveRules.class,
        PickedPartGuards.class, FeatPickRules.class, org.wolvitor.Spells.services.ClassSpellLists.class})
class SubclassServiceTest {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private SubclassService service;
    @Autowired
    private CharacterClassRepository characterClassRepository;
    @Autowired
    private SubclassRepository subclassRepository;
    @Autowired
    private CharacterClassEntryRepository characterClassEntryRepository;

    private User dm;
    private Campaign campaign;
    private Campaign otherCampaign;

    // DM User and Campaign seeded exactly as
    // ClassEntryAssignmentServiceQueryCountTest.seed, plus a second campaign
    // with a different DM for the cross-campaign 404 cases.
    @BeforeEach
    void seedCampaigns() {
        dm = entityManager.persist(new User(null, "DM", "dm@subclass-service.invalid",
                null, null, true, null, null));
        Campaign seeded = entityManager.persist(new Campaign("Subclass Service Campaign", "code-ss-1",
                new ArrayList<>(List.of(dm)), dm, Collections.emptyList(),
                new SettingsEntity(null, "Subclass Service Campaign", false)));
        campaign = seeded;

        User otherDm = entityManager.persist(new User(null, "Other DM", "other-dm@subclass-service.invalid",
                null, null, true, null, null));
        otherCampaign = entityManager.persist(new Campaign("Other Campaign", "code-ss-2",
                new ArrayList<>(List.of(otherDm)), otherDm, Collections.emptyList(),
                new SettingsEntity(null, "Other Campaign", false)));
    }

    private CharacterClass persistClass(Long campaignId, String name) {
        return entityManager.persist(new CharacterClass(null, campaignId, name, new ArrayList<>()));
    }

    private void addSelectionFeature(CharacterClass cls, String name, int level) {
        Feature feature = new Feature(null, cls, level, name + " description", null, null, new ArrayList<>(), new ArrayList<>());
        feature.setName(name);
        feature.setKind(FeatureKind.SUBCLASS_SELECTION);
        entityManager.persist(feature);
    }

    private Subclass persistSubclass(CharacterClass parent, Long campaignId, String name) {
        return entityManager.persist(new Subclass(null, parent, campaignId, name));
    }

    private CharacterClass reloadClass(Long id) {
        return characterClassRepository.findById(id).orElseThrow();
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void unknownCampaignIs404OnEveryRoute() {
        SubclassRequestDTO request = new SubclassRequestDTO(1L, "X");
        assertThat(service.listGroups(999L, dm.getId()).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(service.getSubclass(999L, dm.getId(), 1L).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(service.createSubclass(999L, dm.getId(), request).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(service.renameSubclass(999L, dm.getId(), 1L, request).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(service.deleteSubclass(999L, dm.getId(), 1L).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(service.clearCasterProgression(999L, dm.getId(), 1L).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void nonDmIsForbiddenOnEveryRoute() {
        User member = entityManager.persist(new User(null, "Member", "member@subclass-service.invalid",
                null, null, true, null, null));
        SubclassRequestDTO request = new SubclassRequestDTO(1L, "X");
        assertThat(service.listGroups(campaign.getId(), member.getId()).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(service.getSubclass(campaign.getId(), member.getId(), 1L).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(service.createSubclass(campaign.getId(), member.getId(), request).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(service.renameSubclass(campaign.getId(), member.getId(), 1L, request).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(service.deleteSubclass(campaign.getId(), member.getId(), 1L).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(service.clearCasterProgression(campaign.getId(), member.getId(), 1L).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void createSubclassOnAGlobalClassWithASelectionFeatureReturns201AndPersists() {
        CharacterClass globalCleric = persistClass(null, "Cleric");
        addSelectionFeature(globalCleric, "Divine Domain", 1);
        flushAndClear();
        CharacterClass cleric = reloadClass(globalCleric.getId());

        ResponseEntity<?> response = service.createSubclass(campaign.getId(), dm.getId(),
                new SubclassRequestDTO(cleric.getId(), "Life Domain"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        SubclassDTO body = (SubclassDTO) response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.getCampaignId()).isEqualTo(campaign.getId());
        assertThat(body.getClassId()).isEqualTo(cleric.getId());
        assertThat(body.getFeatures()).isEmpty();
        flushAndClear();
        assertThat(subclassRepository.findById(body.getId())).isPresent();
    }

    @Test
    void createSubclassWithCasterProgressionStoresAndReturnsIt() {
        CharacterClass globalFighter = persistClass(null, "Fighter");
        addSelectionFeature(globalFighter, "Martial Archetype", 3);
        flushAndClear();
        CharacterClass fighter = reloadClass(globalFighter.getId());

        SubclassRequestDTO request = new SubclassRequestDTO(fighter.getId(), "Eldritch Knight");
        request.setCasterProgression(CasterProgression.THIRD);
        ResponseEntity<?> response = service.createSubclass(campaign.getId(), dm.getId(), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        SubclassDTO body = (SubclassDTO) response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.getCasterProgression()).isEqualTo(CasterProgression.THIRD);
        flushAndClear();
        assertThat(subclassRepository.findById(body.getId()).orElseThrow().getCasterProgression())
                .isEqualTo(CasterProgression.THIRD);
    }

    @Test
    void createSubclassIsBadRequestWhenTheClassHasNoSelectionFeature() {
        CharacterClass globalFighter = persistClass(null, "Fighter");
        flushAndClear();
        CharacterClass fighter = reloadClass(globalFighter.getId());

        ResponseEntity<?> response = service.createSubclass(campaign.getId(), dm.getId(),
                new SubclassRequestDTO(fighter.getId(), "Champion"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(((Map<?, ?>) response.getBody()).get("message")).isEqualTo("Fighter has no Subclass Selection feature");
    }

    @Test
    void createSubclassIsBadRequestWhenTheClassBelongsToAnotherCampaign() {
        CharacterClass otherCampaignClass = persistClass(otherCampaign.getId(), "Other Campaign Cleric");
        addSelectionFeature(otherCampaignClass, "Divine Domain", 1);
        flushAndClear();
        CharacterClass cls = reloadClass(otherCampaignClass.getId());

        ResponseEntity<?> response = service.createSubclass(campaign.getId(), dm.getId(),
                new SubclassRequestDTO(cls.getId(), "Life Domain"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(((Map<?, ?>) response.getBody()).get("message"))
                .isEqualTo("classId must be a global class or a class of this campaign");
    }

    @Test
    void createSubclassIsBadRequestWhenTheNameIsBlankOrTooLong() {
        CharacterClass globalCleric = persistClass(null, "Cleric");
        addSelectionFeature(globalCleric, "Divine Domain", 1);
        flushAndClear();
        CharacterClass cleric = reloadClass(globalCleric.getId());

        assertThat(service.createSubclass(campaign.getId(), dm.getId(), new SubclassRequestDTO(cleric.getId(), " "))
                .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(service.createSubclass(campaign.getId(), dm.getId(), new SubclassRequestDTO(cleric.getId(), "a".repeat(121)))
                .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void createSubclassIsConflictOnADuplicateName() {
        CharacterClass globalCleric = persistClass(null, "Cleric");
        addSelectionFeature(globalCleric, "Divine Domain", 1);
        persistSubclass(globalCleric, campaign.getId(), "Life Domain");
        flushAndClear();
        CharacterClass cleric = reloadClass(globalCleric.getId());

        ResponseEntity<?> response = service.createSubclass(campaign.getId(), dm.getId(),
                new SubclassRequestDTO(cleric.getId(), "  life domain "));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(((Map<?, ?>) response.getBody()).get("message"))
                .isEqualTo("a subclass named 'life domain' already exists for Cleric");
    }

    @Test
    void renameSubclassOkOnItsOwnSubclass() {
        CharacterClass globalCleric = persistClass(null, "Cleric");
        addSelectionFeature(globalCleric, "Divine Domain", 1);
        Subclass lifeDomain = persistSubclass(globalCleric, campaign.getId(), "Life Domain");
        flushAndClear();

        ResponseEntity<?> response = service.renameSubclass(campaign.getId(), dm.getId(), lifeDomain.getId(),
                new SubclassRequestDTO(null, "Life Domain Renamed"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(subclassRepository.findById(lifeDomain.getId()).orElseThrow().getName()).isEqualTo("Life Domain Renamed");
    }

    // --- spellcastingAbility (derived sheet values, Task 3) ---

    @Test
    void subclassPutSetsSpellcastingAbility() {
        CharacterClass globalFighter = persistClass(null, "Fighter");
        addSelectionFeature(globalFighter, "Martial Archetype", 3);
        Subclass ek = persistSubclass(globalFighter, campaign.getId(), "Eldritch Knight");
        flushAndClear();

        SubclassRequestDTO request = new SubclassRequestDTO(null, "Eldritch Knight");
        request.setSpellcastingAbility(org.wolvitor.enums.Ability.INT);
        ResponseEntity<?> response = service.renameSubclass(campaign.getId(), dm.getId(), ek.getId(), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((SubclassDTO) response.getBody()).getSpellcastingAbility()).isEqualTo(org.wolvitor.enums.Ability.INT);
        flushAndClear();
        assertThat(subclassRepository.findById(ek.getId()).orElseThrow().getSpellcastingAbility())
                .isEqualTo(org.wolvitor.enums.Ability.INT);
    }

    @Test
    void subclassPutWithNullLeavesItUnchanged() {
        CharacterClass globalFighter = persistClass(null, "Fighter");
        addSelectionFeature(globalFighter, "Martial Archetype", 3);
        Subclass ek = persistSubclass(globalFighter, campaign.getId(), "Eldritch Knight");
        ek.setSpellcastingAbility(org.wolvitor.enums.Ability.INT);
        flushAndClear();

        ResponseEntity<?> response = service.renameSubclass(campaign.getId(), dm.getId(), ek.getId(),
                new SubclassRequestDTO(null, "Eldritch Knight Renamed"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((SubclassDTO) response.getBody()).getSpellcastingAbility()).isEqualTo(org.wolvitor.enums.Ability.INT);
        flushAndClear();
        assertThat(subclassRepository.findById(ek.getId()).orElseThrow().getSpellcastingAbility())
                .isEqualTo(org.wolvitor.enums.Ability.INT);
    }

    @Test
    void clearingCasterProgressionAlsoClearsSpellcastingAbility() {
        CharacterClass globalFighter = persistClass(null, "Fighter");
        addSelectionFeature(globalFighter, "Martial Archetype", 3);
        Subclass ek = persistSubclass(globalFighter, campaign.getId(), "Eldritch Knight");
        ek.setCasterProgression(CasterProgression.THIRD);
        ek.setSpellcastingAbility(org.wolvitor.enums.Ability.INT);
        flushAndClear();

        ResponseEntity<?> response = service.clearCasterProgression(campaign.getId(), dm.getId(), ek.getId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((SubclassDTO) response.getBody()).getSpellcastingAbility()).isNull();
        flushAndClear();
        assertThat(subclassRepository.findById(ek.getId()).orElseThrow().getSpellcastingAbility()).isNull();
    }

    @Test
    void spellListClassRoundTrips() {
        CharacterClass globalFighter = persistClass(null, "Fighter");
        addSelectionFeature(globalFighter, "Martial Archetype", 3);
        CharacterClass wizard = persistClass(null, "Wizard");
        flushAndClear();

        SubclassRequestDTO request = new SubclassRequestDTO(globalFighter.getId(), "Eldritch Knight");
        request.setCasterProgression(CasterProgression.THIRD);
        request.setSpellListClassId(wizard.getId());
        ResponseEntity<?> created = service.createSubclass(campaign.getId(), dm.getId(), request);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        SubclassDTO body = (SubclassDTO) created.getBody();
        assertThat(body.getSpellListClassId()).isEqualTo(wizard.getId());
        flushAndClear();
        assertThat(subclassRepository.findById(body.getId()).orElseThrow().getSpellListClass().getId())
                .isEqualTo(wizard.getId());

        // A name-only PUT leaves it; clearing the progression clears it too.
        ResponseEntity<?> renamed = service.renameSubclass(campaign.getId(), dm.getId(), body.getId(),
                new SubclassRequestDTO(null, "Eldritch Knight II"));
        assertThat(((SubclassDTO) renamed.getBody()).getSpellListClassId()).isEqualTo(wizard.getId());
        ResponseEntity<?> cleared = service.clearCasterProgression(campaign.getId(), dm.getId(), body.getId());
        assertThat(((SubclassDTO) cleared.getBody()).getSpellListClassId()).isNull();
    }

    private SubclassDTO persistCastingSubclassWithList(CharacterClass wizard) {
        CharacterClass globalFighter = persistClass(null, "Fighter");
        addSelectionFeature(globalFighter, "Martial Archetype", 3);
        flushAndClear();
        SubclassRequestDTO request = new SubclassRequestDTO(globalFighter.getId(), "Eldritch Knight");
        request.setCasterProgression(CasterProgression.THIRD);
        request.setSpellListClassId(wizard.getId());
        return (SubclassDTO) service.createSubclass(campaign.getId(), dm.getId(), request).getBody();
    }

    @Test
    void clearSpellListClassKeepsCasting() {
        CharacterClass wizard = persistClass(null, "Wizard");
        SubclassDTO created = persistCastingSubclassWithList(wizard);
        flushAndClear();

        SubclassRequestDTO request = new SubclassRequestDTO(null, "Eldritch Knight");
        request.setClearSpellListClass(true);
        ResponseEntity<?> response = service.renameSubclass(campaign.getId(), dm.getId(), created.getId(), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        SubclassDTO body = (SubclassDTO) response.getBody();
        assertThat(body.getSpellListClassId()).isNull();
        assertThat(body.getCasterProgression()).isEqualTo(CasterProgression.THIRD);
        flushAndClear();
        Subclass stored = subclassRepository.findById(created.getId()).orElseThrow();
        assertThat(stored.getSpellListClass()).isNull();
        assertThat(stored.getCasterProgression()).isEqualTo(CasterProgression.THIRD);
    }

    @Test
    void clearAndSetTogetherIsRejected() {
        CharacterClass wizard = persistClass(null, "Wizard");
        SubclassDTO created = persistCastingSubclassWithList(wizard);
        flushAndClear();

        SubclassRequestDTO request = new SubclassRequestDTO(null, "Renamed");
        request.setClearSpellListClass(true);
        request.setSpellListClassId(wizard.getId());
        ResponseEntity<?> response = service.renameSubclass(campaign.getId(), dm.getId(), created.getId(), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(
                Map.of("message", "Send either spellListClassId or clearSpellListClass, not both."));
        flushAndClear();
        Subclass stored = subclassRepository.findById(created.getId()).orElseThrow();
        assertThat(stored.getName()).isEqualTo("Eldritch Knight");
        assertThat(stored.getSpellListClass().getId()).isEqualTo(wizard.getId());
    }

    @Test
    void settingProgressionToNoneClearsTheList() {
        CharacterClass wizard = persistClass(null, "Wizard");
        SubclassDTO created = persistCastingSubclassWithList(wizard);
        flushAndClear();

        SubclassRequestDTO request = new SubclassRequestDTO(null, "Eldritch Knight");
        request.setCasterProgression(CasterProgression.NONE);
        ResponseEntity<?> response = service.renameSubclass(campaign.getId(), dm.getId(), created.getId(), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((SubclassDTO) response.getBody()).getSpellListClassId()).isNull();
        flushAndClear();
        Subclass stored = subclassRepository.findById(created.getId()).orElseThrow();
        assertThat(stored.getSpellListClass()).isNull();
        assertThat(stored.getCasterProgression()).isEqualTo(CasterProgression.NONE);
    }

    @Test
    void nameOnlyUpdateStillKeepsTheList() {
        CharacterClass wizard = persistClass(null, "Wizard");
        SubclassDTO created = persistCastingSubclassWithList(wizard);
        flushAndClear();

        ResponseEntity<?> response = service.renameSubclass(campaign.getId(), dm.getId(), created.getId(),
                new SubclassRequestDTO(null, "Eldritch Knight II"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((SubclassDTO) response.getBody()).getSpellListClassId()).isEqualTo(wizard.getId());
    }

    @Test
    void spellListClassOfAnotherCampaignIsRejected() {
        CharacterClass globalFighter = persistClass(null, "Fighter");
        addSelectionFeature(globalFighter, "Martial Archetype", 3);
        CharacterClass theirs = persistClass(otherCampaign.getId(), "Their Mage");
        flushAndClear();

        SubclassRequestDTO request = new SubclassRequestDTO(globalFighter.getId(), "Eldritch Knight");
        request.setCasterProgression(CasterProgression.THIRD);
        request.setSpellListClassId(theirs.getId());
        ResponseEntity<?> response = service.createSubclass(campaign.getId(), dm.getId(), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "Unknown class."));
    }

    @Test
    void spellListClassNeedsACastingSubclass() {
        CharacterClass globalFighter = persistClass(null, "Fighter");
        addSelectionFeature(globalFighter, "Martial Archetype", 3);
        CharacterClass wizard = persistClass(null, "Wizard");
        flushAndClear();

        for (CasterProgression progression : new CasterProgression[]{null, CasterProgression.NONE}) {
            SubclassRequestDTO request = new SubclassRequestDTO(globalFighter.getId(), "Brawler " + progression);
            request.setCasterProgression(progression);
            request.setSpellListClassId(wizard.getId());
            ResponseEntity<?> response = service.createSubclass(campaign.getId(), dm.getId(), request);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(response.getBody()).isEqualTo(
                    Map.of("message", "Only a casting subclass can name a spell list."));
        }
    }

    @Test
    void renameSubclassAppliesCasterProgressionButANullValueLeavesItUnchanged() {
        CharacterClass globalFighter = persistClass(null, "Fighter");
        addSelectionFeature(globalFighter, "Martial Archetype", 3);
        Subclass eldritchKnight = persistSubclass(globalFighter, campaign.getId(), "Eldritch Knight");
        flushAndClear();

        // A non-null value updates it, same as name.
        SubclassRequestDTO withProgression = new SubclassRequestDTO(null, "Eldritch Knight");
        withProgression.setCasterProgression(CasterProgression.THIRD);
        ResponseEntity<?> setResponse = service.renameSubclass(campaign.getId(), dm.getId(), eldritchKnight.getId(),
                withProgression);
        assertThat(setResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((SubclassDTO) setResponse.getBody()).getCasterProgression()).isEqualTo(CasterProgression.THIRD);
        flushAndClear();
        assertThat(subclassRepository.findById(eldritchKnight.getId()).orElseThrow().getCasterProgression())
                .isEqualTo(CasterProgression.THIRD);

        // A name-only PUT (casterProgression left null/absent, the DM
        // rename flow's actual body) must not wipe the stored progression --
        // same null-means-unchanged convention as
        // CharacterClass.casterProgression on ClassManagementService.editClass.
        SubclassRequestDTO nameOnly = new SubclassRequestDTO(null, "Eldritch Knight Renamed");
        ResponseEntity<?> renameResponse = service.renameSubclass(campaign.getId(), dm.getId(), eldritchKnight.getId(),
                nameOnly);
        assertThat(renameResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((SubclassDTO) renameResponse.getBody()).getCasterProgression()).isEqualTo(CasterProgression.THIRD);
        flushAndClear();
        Subclass reloaded = subclassRepository.findById(eldritchKnight.getId()).orElseThrow();
        assertThat(reloaded.getName()).isEqualTo("Eldritch Knight Renamed");
        assertThat(reloaded.getCasterProgression()).isEqualTo(CasterProgression.THIRD);
    }

    @Test
    void renameSubclassIs404OnAGlobalSubclass() {
        CharacterClass globalCleric = persistClass(null, "Cleric");
        addSelectionFeature(globalCleric, "Divine Domain", 1);
        Subclass globalLifeDomain = persistSubclass(globalCleric, null, "Life Domain");
        flushAndClear();

        SubclassRequestDTO request = new SubclassRequestDTO(null, "New Name");
        request.setCasterProgression(CasterProgression.FULL);
        ResponseEntity<?> response = service.renameSubclass(campaign.getId(), dm.getId(), globalLifeDomain.getId(),
                request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        flushAndClear();
        assertThat(subclassRepository.findById(globalLifeDomain.getId()).orElseThrow().getCasterProgression())
                .isNull();
    }

    @Test
    void renameSubclassIs404OnAnotherCampaignsSubclass() {
        CharacterClass globalCleric = persistClass(null, "Cleric");
        addSelectionFeature(globalCleric, "Divine Domain", 1);
        Subclass otherCampaignSubclass = persistSubclass(globalCleric, otherCampaign.getId(), "Storm Domain");
        flushAndClear();

        ResponseEntity<?> response = service.renameSubclass(campaign.getId(), dm.getId(), otherCampaignSubclass.getId(),
                new SubclassRequestDTO(null, "New Name"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void renameSubclassIsConflictOnAClash() {
        CharacterClass globalCleric = persistClass(null, "Cleric");
        addSelectionFeature(globalCleric, "Divine Domain", 1);
        persistSubclass(globalCleric, campaign.getId(), "Life Domain");
        Subclass tempestDomain = persistSubclass(globalCleric, campaign.getId(), "Tempest Domain");
        flushAndClear();

        ResponseEntity<?> response = service.renameSubclass(campaign.getId(), dm.getId(), tempestDomain.getId(),
                new SubclassRequestDTO(null, "life domain"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    // --- clearCasterProgression (Task 5): the only way back to "inherit
    // from class" once renameSubclass has set an override -- renameSubclass
    // itself treats a null casterProgression in the request body as "leave
    // it unchanged," so this is a dedicated route, not a PUT with a null. ---

    @Test
    void clearCasterProgressionNullsAStoredValueAndTheDtoReflectsIt() {
        CharacterClass globalFighter = persistClass(null, "Fighter");
        addSelectionFeature(globalFighter, "Martial Archetype", 3);
        Subclass eldritchKnight = persistSubclass(globalFighter, campaign.getId(), "Eldritch Knight");
        eldritchKnight.setCasterProgression(CasterProgression.THIRD);
        flushAndClear();

        ResponseEntity<?> response = service.clearCasterProgression(campaign.getId(), dm.getId(), eldritchKnight.getId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        SubclassDTO body = (SubclassDTO) response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.getCasterProgression()).isNull();
        flushAndClear();
        assertThat(subclassRepository.findById(eldritchKnight.getId()).orElseThrow().getCasterProgression())
                .isNull();
    }

    @Test
    void clearCasterProgressionOnAnAlreadyNullProgressionIsANoOp() {
        CharacterClass globalCleric = persistClass(null, "Cleric");
        addSelectionFeature(globalCleric, "Divine Domain", 1);
        Subclass lifeDomain = persistSubclass(globalCleric, campaign.getId(), "Life Domain");
        flushAndClear();

        ResponseEntity<?> response = service.clearCasterProgression(campaign.getId(), dm.getId(), lifeDomain.getId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        SubclassDTO body = (SubclassDTO) response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.getCasterProgression()).isNull();
        flushAndClear();
        assertThat(subclassRepository.findById(lifeDomain.getId()).orElseThrow().getCasterProgression())
                .isNull();
    }

    @Test
    void clearCasterProgressionIs404OnAGlobalSubclass() {
        CharacterClass globalCleric = persistClass(null, "Cleric");
        addSelectionFeature(globalCleric, "Divine Domain", 1);
        Subclass globalLifeDomain = persistSubclass(globalCleric, null, "Life Domain");
        globalLifeDomain.setCasterProgression(CasterProgression.FULL);
        flushAndClear();

        ResponseEntity<?> response = service.clearCasterProgression(campaign.getId(), dm.getId(), globalLifeDomain.getId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        flushAndClear();
        assertThat(subclassRepository.findById(globalLifeDomain.getId()).orElseThrow().getCasterProgression())
                .isEqualTo(CasterProgression.FULL);
    }

    @Test
    void clearCasterProgressionIs404OnAnotherCampaignsSubclass() {
        CharacterClass globalCleric = persistClass(null, "Cleric");
        addSelectionFeature(globalCleric, "Divine Domain", 1);
        Subclass otherCampaignSubclass = persistSubclass(globalCleric, otherCampaign.getId(), "Storm Domain");
        otherCampaignSubclass.setCasterProgression(CasterProgression.HALF);
        flushAndClear();

        ResponseEntity<?> response = service.clearCasterProgression(campaign.getId(), dm.getId(), otherCampaignSubclass.getId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void deleteSubclassIsConflictWhenAnEntryLinksIt() {
        CharacterClass globalCleric = persistClass(null, "Cleric");
        addSelectionFeature(globalCleric, "Divine Domain", 1);
        Subclass lifeDomain = persistSubclass(globalCleric, campaign.getId(), "Life Domain");

        Character character = new Character();
        character.setCampaignId(campaign.getId());
        character.setOwnerId(dm.getId());
        character.setName("Test Character");
        entityManager.persist(character);

        Class entry = new Class();
        entry.setCharacter(character);
        entry.setName("Cleric");
        entry.setLinkedClass(globalCleric);
        entry.setLinkedSubclass(lifeDomain);
        entityManager.persist(entry);
        flushAndClear();

        ResponseEntity<?> response = service.deleteSubclass(campaign.getId(), dm.getId(), lifeDomain.getId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(((Map<?, ?>) response.getBody()).get("message"))
                .isEqualTo("1 character class entry uses this subclass; assign them another subclass first");
    }

    @Test
    void deleteSubclassRemovesItAndCascadesItsFeatures() {
        CharacterClass globalCleric = persistClass(null, "Cleric");
        addSelectionFeature(globalCleric, "Divine Domain", 1);
        Subclass lifeDomain = persistSubclass(globalCleric, campaign.getId(), "Life Domain");
        Feature subclassFeature = new Feature(null, null, 1, "Blessing of the Trickster", null, null, new ArrayList<>(), new ArrayList<>());
        subclassFeature.setSubclass(lifeDomain);
        entityManager.persist(subclassFeature);
        flushAndClear();
        Long featureId = subclassFeature.getId();

        ResponseEntity<?> response = service.deleteSubclass(campaign.getId(), dm.getId(), lifeDomain.getId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        flushAndClear();
        assertThat(subclassRepository.findById(lifeDomain.getId())).isEmpty();
        assertThat(entityManager.find(Feature.class, featureId)).isNull();
    }

    @Test
    void listGroupsListsOneGroupPerReadableClassWithASelectionFeature() {
        CharacterClass globalCleric = persistClass(null, "Cleric");
        addSelectionFeature(globalCleric, "Divine Domain", 1);
        Subclass lifeDomain = persistSubclass(globalCleric, null, "Life Domain");

        // No selection feature -- must not get a group.
        persistClass(null, "Fighter");

        CharacterClass homebrewWithoutSelection = persistClass(campaign.getId(), "Cleric (Homebrew A)");
        homebrewWithoutSelection.setReplacesClass(globalCleric);

        CharacterClass homebrewWithSelection = persistClass(campaign.getId(), "Cleric (Homebrew B)");
        homebrewWithSelection.setReplacesClass(globalCleric);
        addSelectionFeature(homebrewWithSelection, "Homebrew Divine Domain", 3);
        Subclass homebrewSub = persistSubclass(homebrewWithSelection, campaign.getId(), "Storm Domain");

        // Another campaign's class with a selection feature -- must not be listed.
        CharacterClass otherCampaignClass = persistClass(otherCampaign.getId(), "Warblade");
        addSelectionFeature(otherCampaignClass, "Warblade Path", 1);
        persistSubclass(otherCampaignClass, otherCampaign.getId(), "Iron Path");

        flushAndClear();

        ResponseEntity<?> response = service.listGroups(campaign.getId(), dm.getId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        @SuppressWarnings("unchecked")
        List<SubclassGroupDTO> groups = (List<SubclassGroupDTO>) response.getBody();
        assertThat(groups).isNotNull();
        assertThat(groups).extracting(SubclassGroupDTO::getClassId)
                .containsExactlyInAnyOrder(globalCleric.getId(), homebrewWithSelection.getId())
                .doesNotContain(otherCampaignClass.getId());

        SubclassGroupDTO clericGroup = groups.stream()
                .filter(g -> g.getClassId().equals(globalCleric.getId())).findFirst().orElseThrow();
        assertThat(clericGroup.getSelectionFeatureName()).isEqualTo("Divine Domain");
        assertThat(clericGroup.getSelectionLevel()).isEqualTo(1);
        assertThat(clericGroup.getSubclasses()).extracting(SubclassDTO::getId).containsExactly(lifeDomain.getId());

        SubclassGroupDTO homebrewGroup = groups.stream()
                .filter(g -> g.getClassId().equals(homebrewWithSelection.getId())).findFirst().orElseThrow();
        assertThat(homebrewGroup.getSelectionFeatureName()).isEqualTo("Homebrew Divine Domain");
        assertThat(homebrewGroup.getSelectionLevel()).isEqualTo(3);
        assertThat(homebrewGroup.getSubclasses()).extracting(SubclassDTO::getId)
                .containsExactlyInAnyOrder(homebrewSub.getId(), lifeDomain.getId());
        assertThat(homebrewGroup.getSubclasses()).filteredOn(s -> s.getId().equals(lifeDomain.getId()))
                .allSatisfy(s -> assertThat(s.isInherited()).isTrue());
        assertThat(homebrewGroup.getSubclasses()).filteredOn(s -> s.getId().equals(homebrewSub.getId()))
                .allSatisfy(s -> assertThat(s.isInherited()).isFalse());
    }

    @Test
    void getSubclassReadsAGlobalSubclassButNotAnotherCampaignsSubclass() {
        CharacterClass globalCleric = persistClass(null, "Cleric");
        addSelectionFeature(globalCleric, "Divine Domain", 1);
        Subclass globalLifeDomain = persistSubclass(globalCleric, null, "Life Domain");
        Subclass otherCampaignSubclass = persistSubclass(globalCleric, otherCampaign.getId(), "Storm Domain");
        flushAndClear();

        assertThat(service.getSubclass(campaign.getId(), dm.getId(), globalLifeDomain.getId()).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(service.getSubclass(campaign.getId(), dm.getId(), otherCampaignSubclass.getId()).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    // --- the feature-tree routes (Task 5) ---

    private static FeatureRequestDTO featureRequest(FeatureKind kind, int level, String name) {
        FeatureRequestDTO request = new FeatureRequestDTO(level, name + " description", null, null);
        request.setName(name);
        request.setKind(kind);
        if (kind == FeatureKind.CHOICE) {
            request.setPickCounts(List.of(new PickCountRowDTO(level, 1)));
        }
        return request;
    }

    private static ActionRequestDTO actionRequest(String name) {
        ActionRequestDTO request = new ActionRequestDTO(ActionType.ACTION, false, name + " description", null,
                null, null, null, null, List.of());
        request.setName(name);
        return request;
    }

    private static ConditionEffectRequestDTO conditionEffectRequest() {
        ConditionEffectRequestDTO request = new ConditionEffectRequestDTO();
        request.setEffectType(EffectType.CONDITION);
        request.setCondition(Conditions.POISONED);
        request.setMode(ConditionEffectMode.IMMUNE);
        return request;
    }

    private static FeatureDTO featureNamed(SubclassDTO dto, String name) {
        return dto.getFeatures().stream().filter(f -> f.getName().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void featureTreeRoutesBuildASubclassTreeEndToEnd() {
        CharacterClass globalCleric = persistClass(null, "Cleric");
        addSelectionFeature(globalCleric, "Divine Domain", 1);
        flushAndClear();
        Long campaignId = campaign.getId();
        Long subclassId = ((SubclassDTO) service.createSubclass(campaignId, dm.getId(),
                new SubclassRequestDTO(globalCleric.getId(), "Life Domain")).getBody()).getId();

        ResponseEntity<?> granted = service.addFeature(campaignId, dm.getId(), subclassId,
                featureRequest(FeatureKind.GRANTED, 1, "Disciple of Life"));
        assertThat(granted.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        FeatureDTO grantedDto = featureNamed((SubclassDTO) granted.getBody(), "Disciple of Life");
        assertThat(grantedDto.getKind()).isEqualTo(FeatureKind.GRANTED);
        assertThat(grantedDto.getLevel()).isEqualTo(1);

        ResponseEntity<?> action = service.addAction(campaignId, dm.getId(), subclassId, grantedDto.getId(),
                actionRequest("Preserve Life"));
        assertThat(action.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(featureNamed((SubclassDTO) action.getBody(), "Disciple of Life").getActions())
                .extracting(ActionDTO::getName).containsExactly("Preserve Life");

        ResponseEntity<?> choice = service.addFeature(campaignId, dm.getId(), subclassId,
                featureRequest(FeatureKind.CHOICE, 1, "Blessed Healer"));
        assertThat(choice.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Long choiceId = featureNamed((SubclassDTO) choice.getBody(), "Blessed Healer").getId();

        ResponseEntity<?> option = service.addOption(campaignId, dm.getId(), subclassId, choiceId,
                new OptionRequestDTO("Bonus Proficiency", "Heavy armor", null, null));
        assertThat(option.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(featureNamed((SubclassDTO) option.getBody(), "Blessed Healer").getOptions())
                .extracting(FeatureDTO::getName).containsExactly("Bonus Proficiency");

        ResponseEntity<?> selection = service.addFeature(campaignId, dm.getId(), subclassId,
                featureRequest(FeatureKind.SUBCLASS_SELECTION, 1, "Nested Domain"));
        assertThat(selection.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(((Map<?, ?>) selection.getBody()).get("message"))
                .isEqualTo("a subclass can't have a Subclass Selection feature");

        flushAndClear();
        SubclassDTO stored = (SubclassDTO) service.getSubclass(campaignId, dm.getId(), subclassId).getBody();
        assertThat(stored.getFeatures()).extracting(FeatureDTO::getName)
                .containsExactlyInAnyOrder("Disciple of Life", "Blessed Healer");
        assertThat(featureNamed(stored, "Disciple of Life").getActions()).hasSize(1);
        assertThat(featureNamed(stored, "Blessed Healer").getOptions()).hasSize(1);
    }

    private record TreeIds(Long subclassId, Long featureId, Long choiceId, Long actionId, Long passiveId,
                           Long effectId) {
    }

    // A feature, a choice, an action, a passive and an effect on the
    // subclass, so every route would find its target if the subclass
    // lookup let it through.
    private TreeIds seedTree(Subclass subclass) {
        Feature feature = new Feature(null, null, 1, "Disciple of Life description", null, null, new ArrayList<>(), new ArrayList<>());
        feature.setName("Disciple of Life");
        feature.setSubclass(subclass);
        entityManager.persist(feature);
        Feature choice = new Feature(null, null, 1, "Blessed Healer description", null, null, new ArrayList<>(), new ArrayList<>());
        choice.setName("Blessed Healer");
        choice.setKind(FeatureKind.CHOICE);
        choice.setSubclass(subclass);
        entityManager.persist(choice);
        Action action = new Action(null, feature, ActionType.ACTION, false, "Preserve Life", null,
                null, null, null, null, new ArrayList<>());
        action.setName("Preserve Life");
        entityManager.persist(action);
        Passive passive = entityManager.persist(new Passive(null, feature, "Aura", "Aura description",
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>()));
        ConditionEffect effect = new ConditionEffect();
        effect.setPassive(passive);
        effect.setCondition(Conditions.POISONED);
        effect.setMode(ConditionEffectMode.IMMUNE);
        entityManager.persist(effect);
        return new TreeIds(subclass.getId(), feature.getId(), choice.getId(), action.getId(), passive.getId(),
                effect.getId());
    }

    private void assertEveryTreeRouteIs404(TreeIds ids) {
        Long c = campaign.getId();
        Long u = dm.getId();
        Long s = ids.subclassId();
        Long f = ids.featureId();
        Long p = ids.passiveId();
        List<ResponseEntity<?>> responses = List.of(
                service.addFeature(c, u, s, featureRequest(FeatureKind.GRANTED, 1, "New Feature")),
                service.editFeature(c, u, s, f, featureRequest(FeatureKind.GRANTED, 1, "Renamed")),
                service.removeFeature(c, u, s, f),
                service.addOption(c, u, s, ids.choiceId(), new OptionRequestDTO("Option", "Option description", null, null)),
                service.addAction(c, u, s, f, actionRequest("New Action")),
                service.editAction(c, u, s, f, ids.actionId(), actionRequest("Renamed Action")),
                service.removeAction(c, u, s, f, ids.actionId()),
                service.addPassive(c, u, s, f, new PassiveRequestDTO("New Aura", "desc", List.of())),
                service.editPassive(c, u, s, f, p, new PassiveRequestDTO("Renamed Aura", "desc", List.of())),
                service.removePassive(c, u, s, f, p),
                service.addEffect(c, u, s, f, p, conditionEffectRequest()),
                service.editEffect(c, u, s, f, p, "CONDITION", ids.effectId(), conditionEffectRequest()),
                service.removeEffect(c, u, s, f, p, "CONDITION", ids.effectId()));
        assertThat(responses).hasSize(13)
                .allSatisfy(r -> assertThat(r.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void aFirstClassOnlyProficiencyEffectIsRejectedOnASubclassFeature() {
        CharacterClass cleric = persistClass(null, "Cleric");
        addSelectionFeature(cleric, "Divine Domain", 1);
        TreeIds ids = seedTree(persistSubclass(cleric, campaign.getId(), "Life Domain"));
        flushAndClear();
        org.wolvitor.dtos.Classes.ProficiencyEffectRequestDTO request = new org.wolvitor.dtos.Classes.ProficiencyEffectRequestDTO();
        request.setEffectType(EffectType.PROFICIENCY);
        request.setCategory(org.wolvitor.enums.ProficiencyCategory.ARMOR);
        request.setValue("HEAVY_ARMOR");
        request.setFirstClassOnly(true);

        ResponseEntity<?> response = service.addEffect(campaign.getId(), dm.getId(), ids.subclassId(),
                ids.featureId(), ids.passiveId(), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(Map.of("message", "firstClassOnly is only allowed on class features"));

        request.setFirstClassOnly(null);
        assertThat(service.addEffect(campaign.getId(), dm.getId(), ids.subclassId(), ids.featureId(), ids.passiveId(),
                request).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void everyTreeRouteIs404OnAGlobalSubclass() {
        CharacterClass globalCleric = persistClass(null, "Cleric");
        addSelectionFeature(globalCleric, "Divine Domain", 1);
        TreeIds ids = seedTree(persistSubclass(globalCleric, null, "Life Domain"));
        flushAndClear();

        assertEveryTreeRouteIs404(ids);

        flushAndClear();
        assertThat(subclassRepository.findById(ids.subclassId()).orElseThrow().getFeatures()).hasSize(2);
    }

    @Test
    void everyTreeRouteIs404OnAnotherCampaignsSubclass() {
        CharacterClass globalCleric = persistClass(null, "Cleric");
        addSelectionFeature(globalCleric, "Divine Domain", 1);
        TreeIds ids = seedTree(persistSubclass(globalCleric, otherCampaign.getId(), "Storm Domain"));
        flushAndClear();

        assertEveryTreeRouteIs404(ids);

        flushAndClear();
        assertThat(subclassRepository.findById(ids.subclassId()).orElseThrow().getFeatures()).hasSize(2);
    }
}
