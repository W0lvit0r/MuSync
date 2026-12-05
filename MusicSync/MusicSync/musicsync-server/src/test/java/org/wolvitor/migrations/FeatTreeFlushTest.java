package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.TestPropertySource;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.services.ActionPassiveRules;
import org.wolvitor.Classes.services.FeatCatalog;
import org.wolvitor.Classes.services.FeatPickRules;
import org.wolvitor.Classes.services.FeatService;
import org.wolvitor.Classes.services.FeatureTreeOperations;
import org.wolvitor.Classes.services.SubclassCatalog;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.Classes.FeatureDTO;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.OptionRequestDTO;
import org.wolvitor.dtos.Classes.PickCountRowDTO;
import org.wolvitor.dtos.Feats.FeatDTO;
import org.wolvitor.dtos.Feats.FeatRequestDTO;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.AbilityPurpose;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Final review Important 1: none of FeatureTreeOperations' addSelection,
// editFeature or removeFeature on a nested Selection, or FeatService's
// deleteFeat, had ever been flushed against the real V31 schema.
// FeatServiceTest and FeatImporterTest run on H2 (@DataJpaTest builds the
// schema from the entities), which has none of V31's CHECKs
// (features_single_owner, features_parent_only_option_or_choice,
// features_selection_type_on_choice, character_feat_picks_one_value) and
// can't show the delete ordering under features.parent_feature_id, which
// has no ON DELETE action (V29). This mirrors FeatureKindsFlushTest's
// pattern on the class side, but through FeatService's tree routes (D6-D8)
// instead of raw entity manipulation.
// This test's @Import set is unique among the Postgres-backed test classes,
// so it gets its own cached Spring context and its own HikariCP pool
// alongside every other one that stays open for the rest of the suite. A
// single test doesn't need the default pool size (10); a small cap keeps
// this context's share of the shared container's max_connections modest.
@Import({FeatService.class, FeatCatalog.class, FeatureTreeOperations.class, ActionPassiveRules.class,
        SubclassCatalog.class, FeatPickRules.class, org.wolvitor.Spells.services.ClassSpellLists.class})
@TestPropertySource(properties = {
        "spring.datasource.hikari.maximum-pool-size=3",
        "spring.datasource.hikari.minimum-idle=1"
})
class FeatTreeFlushTest extends PostgresMigrationTestBase {

    @Autowired
    private FeatService service;
    @Autowired
    private TestEntityManager entityManager;

    private User dm;
    private Campaign campaign;

    private void seedCampaign() {
        dm = entityManager.persist(new User(null, "DM", "dm@feat-tree-flush.invalid",
                null, null, true, null, null));
        campaign = entityManager.persist(new Campaign("Feat Tree Flush Campaign", "code-ftf-1",
                new ArrayList<>(List.of(dm)), dm, Collections.emptyList(),
                new SettingsEntity(null, "Feat Tree Flush Campaign", false)));
        entityManager.flush();
    }

    private CharacterClass persistClass(String name) {
        CharacterClass cls = new CharacterClass(null, null, name, new ArrayList<>());
        entityManager.persist(cls);
        entityManager.flush();
        return cls;
    }

    private static FeatureRequestDTO part(FeatureKind kind, String name) {
        FeatureRequestDTO request = new FeatureRequestDTO(1, name + " description", null, null);
        request.setKind(kind);
        request.setName(name);
        if (kind == FeatureKind.CHOICE) {
            request.setPickCounts(List.of(new PickCountRowDTO(1, 1)));
        }
        return request;
    }

    private static FeatureRequestDTO spellSelection(String name, int level, Long classId) {
        FeatureRequestDTO request = part(FeatureKind.CHOICE, name);
        request.setSelectionType(SelectionType.SPELLS);
        request.setSpellLevel(level);
        request.setSpellClassId(classId);
        return request;
    }

    private static FeatureRequestDTO abilitySelection(String name, int picks, Ability... abilities) {
        FeatureRequestDTO request = part(FeatureKind.CHOICE, name);
        request.setPickCounts(List.of(new PickCountRowDTO(1, picks)));
        request.setSelectionType(SelectionType.ABILITY);
        request.setAbilityPurpose(AbilityPurpose.SCORE_INCREASE);
        request.setAbilities(List.of(abilities));
        return request;
    }

    private static FeatureDTO named(List<FeatureDTO> features, String name) {
        return features.stream().filter(f -> f.getName().equals(name)).findFirst().orElseThrow();
    }

    // Every feature id in the tree, top-level parts and every level of
    // nesting included -- collected while the feat is still alive, so the
    // post-delete assertions have something concrete to check for absence.
    private static void collectIds(List<FeatureDTO> features, List<Long> ids) {
        for (FeatureDTO feature : features) {
            ids.add(feature.getId());
            collectIds(feature.getOptions(), ids);
        }
    }

    private FeatDTO body(ResponseEntity<?> response) {
        assertThat(response.getStatusCode()).isIn(HttpStatus.OK, HttpStatus.CREATED);
        return (FeatDTO) response.getBody();
    }

    // A plain comma-joined id list, not a bind parameter: Hibernate native
    // queries don't expand a List the way JPQL does, and every id here comes
    // from this test's own DTOs, never external input.
    private long countIn(String table, String column, List<Long> ids) {
        entityManager.flush();
        String idList = ids.stream().map(String::valueOf).reduce((a, b) -> a + "," + b).orElse("-1");
        return ((Number) entityManager.getEntityManager()
                .createNativeQuery("select count(*) from " + table + " where " + column + " in (" + idList + ")")
                .getSingleResult()).longValue();
    }

    @Test
    void aHomebrewFeatTreeSurvivesCreateEditRemoveAndDeleteOnPostgres() {
        seedCampaign();
        CharacterClass wizard = persistClass("Flush Wizard");

        FeatDTO created = body(service.createFeat(campaign.getId(), dm.getId(),
                requestFeat("Flush Feat")));
        Long featId = created.getId();

        // A GRANTED part.
        body(service.addFeature(campaign.getId(), dm.getId(), featId, part(FeatureKind.GRANTED, "Rain Step")));
        entityManager.flush();

        // An OPTIONS Selection with two options.
        FeatDTO afterChoice = body(service.addFeature(campaign.getId(), dm.getId(), featId,
                part(FeatureKind.CHOICE, "Spell List")));
        Long spellListId = named(afterChoice.getFeatures(), "Spell List").getId();
        entityManager.flush();

        body(service.addOption(campaign.getId(), dm.getId(), featId, spellListId,
                new OptionRequestDTO("Wizard", "Arcane.", null, null)));
        entityManager.flush();
        FeatDTO afterSecondOption = body(service.addOption(campaign.getId(), dm.getId(), featId, spellListId,
                new OptionRequestDTO("Cleric", "Divine.", null, null)));
        entityManager.flush();
        Long wizardOptionId = named(afterSecondOption.getFeatures(), "Spell List").getOptions().get(0).getId();

        // Under the Wizard option: a nested SPELLS Selection with a spell class...
        FeatDTO afterSpells = body(service.addSelection(campaign.getId(), dm.getId(), featId, wizardOptionId,
                spellSelection("Cantrips", 0, wizard.getId())));
        entityManager.flush();

        // ...and a nested ABILITY Selection.
        FeatDTO afterAbility = body(service.addSelection(campaign.getId(), dm.getId(), featId, wizardOptionId,
                abilitySelection("Focus", 1, Ability.INT)));
        entityManager.flush();
        FeatureDTO wizardOption = named(afterAbility.getFeatures(), "Spell List").getOptions().get(0);
        Long abilitySelectionId = named(wizardOption.getOptions(), "Focus").getId();

        List<Long> treeIds = new ArrayList<>();
        collectIds(afterAbility.getFeatures(), treeIds);
        assertThat(treeIds).hasSize(6); // Rain Step, Spell List, Wizard, Cleric, Cantrips, Focus

        // Edit the nested ABILITY Selection: change its abilities and pick count.
        FeatureRequestDTO editedAbility = abilitySelection("Focus", 2, Ability.INT, Ability.WIS);
        FeatDTO afterEdit = body(service.editFeature(campaign.getId(), dm.getId(), featId, abilitySelectionId,
                editedAbility));
        entityManager.flush();
        FeatureDTO editedFocus = named(named(afterEdit.getFeatures(), "Spell List").getOptions().get(0).getOptions(),
                "Focus");
        assertThat(editedFocus.getAbilities()).containsExactlyInAnyOrder(Ability.INT, Ability.WIS);
        assertThat(editedFocus.getPickCounts()).extracting(PickCountRowDTO::getPicks).containsExactly(2);

        // Remove the Wizard option, which carries both nested Selections.
        body(service.removeFeature(campaign.getId(), dm.getId(), featId, wizardOptionId));
        entityManager.flush();
        entityManager.clear();

        List<Long> removedIds = List.of(wizardOptionId, named(wizardOption.getOptions(), "Cantrips").getId(),
                abilitySelectionId);
        assertThat(countIn("features", "id", removedIds)).isZero();

        // Delete the whole feat.
        ResponseEntity<?> deleted = service.deleteFeat(campaign.getId(), dm.getId(), featId);
        assertThat(deleted.getStatusCode()).isEqualTo(HttpStatus.OK);
        entityManager.flush();
        entityManager.clear();

        assertThat(entityManager.find(Feat.class, featId)).isNull();
        assertThat(countIn("features", "id", treeIds)).isZero();
        assertThat(countIn("feature_pick_counts", "feature_id", treeIds)).isZero();
        assertThat(countIn("feature_selection_abilities", "feature_id", treeIds)).isZero();
    }

    private static FeatRequestDTO requestFeat(String name) {
        FeatRequestDTO request = new FeatRequestDTO();
        request.setName(name);
        request.setRepeatable(false);
        request.setPrerequisites(List.of());
        return request;
    }
}
