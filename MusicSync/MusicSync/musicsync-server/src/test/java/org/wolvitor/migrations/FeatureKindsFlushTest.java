package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeaturePickCount;
import org.wolvitor.Classes.services.ActionPassiveRules;
import org.wolvitor.Classes.services.ClassCopier;
import org.wolvitor.Classes.services.FeatureTreeOperations;
import org.wolvitor.Classes.services.SubclassCatalog;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.OptionRequestDTO;
import org.wolvitor.dtos.Classes.PickCountRowDTO;
import org.wolvitor.enums.FeatureKind;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Subclasses Task 3 writes flushed against the real V29 schema: the
// features owner/kind checks (an OPTION has only parent_feature_id, a
// SUBCLASS_SELECTION needs class_id) and the (feature_id, level) unique key
// on feature_pick_counts, which replacing a step table row at the same
// level must not trip.
@Import({FeatureTreeOperations.class, ActionPassiveRules.class, ClassCopier.class, SubclassCatalog.class})
class FeatureKindsFlushTest extends PostgresMigrationTestBase {

    @Autowired
    private FeatureTreeOperations featureTree;
    @Autowired
    private ClassCopier classCopier;
    @Autowired
    private TestEntityManager entityManager;

    private static FeatureRequestDTO request(FeatureKind kind, String name, int level, List<PickCountRowDTO> pickCounts) {
        FeatureRequestDTO r = new FeatureRequestDTO(level, name + " description", null, null);
        r.setName(name);
        r.setKind(kind);
        r.setPickCounts(pickCounts);
        return r;
    }

    private CharacterClass reload(Long classId) {
        entityManager.flush();
        entityManager.clear();
        return entityManager.find(CharacterClass.class, classId);
    }

    private static Feature byKind(CharacterClass clazz, FeatureKind kind) {
        return clazz.getFeatures().stream().filter(f -> f.getKind() == kind).findFirst().orElseThrow();
    }

    @Test
    void choiceOptionsAndPickCountsSurviveCreateEditAndRemove() {
        CharacterClass clazz = entityManager.persist(new CharacterClass(null, null, "Flush Fighter", new ArrayList<>()));
        Long classId = clazz.getId();

        assertThat(featureTree.addFeature(clazz, request(FeatureKind.CHOICE, "Fighting Style", 1,
                List.of(new PickCountRowDTO(1, 1), new PickCountRowDTO(5, 2))))).isNull();
        assertThat(featureTree.addFeature(clazz, request(FeatureKind.SUBCLASS_SELECTION, "Martial Archetype", 3, null))).isNull();
        clazz = reload(classId);
        Long choiceId = byKind(clazz, FeatureKind.CHOICE).getId();

        assertThat(featureTree.addOption(clazz, choiceId, new OptionRequestDTO("Archery", "+2 ranged.", null, null))).isNull();
        assertThat(featureTree.addOption(clazz, choiceId, new OptionRequestDTO("Defense", "+1 AC.", null, null))).isNull();
        clazz = reload(classId);
        Feature choice = byKind(clazz, FeatureKind.CHOICE);
        assertThat(choice.getOptions()).extracting(Feature::getName).containsExactly("Archery", "Defense");
        assertThat(choice.getOptions()).allSatisfy(o -> {
            assertThat(o.getKind()).isEqualTo(FeatureKind.OPTION);
            assertThat(o.getCharacterClass()).isNull();
        });

        // Same level (1) with a new pick count, plus a move of the whole
        // choice from level 1 to 2 in a second edit.
        assertThat(featureTree.editFeature(clazz, choiceId, request(FeatureKind.CHOICE, "Fighting Style", 1,
                List.of(new PickCountRowDTO(1, 2), new PickCountRowDTO(5, 3))))).isNull();
        clazz = reload(classId);
        assertThat(byKind(clazz, FeatureKind.CHOICE).getPickCounts())
                .extracting(FeaturePickCount::getLevel, FeaturePickCount::getPicks)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(1, 2), org.assertj.core.groups.Tuple.tuple(5, 3));

        assertThat(featureTree.editFeature(clazz, choiceId, request(FeatureKind.CHOICE, "Fighting Style", 2,
                List.of(new PickCountRowDTO(2, 1))))).isNull();
        clazz = reload(classId);
        choice = byKind(clazz, FeatureKind.CHOICE);
        assertThat(choice.getLevel()).isEqualTo(2);
        assertThat(choice.getOptions()).extracting(Feature::getLevel).containsExactly(2, 2);
        assertThat(choice.getPickCounts()).extracting(FeaturePickCount::getLevel).containsExactly(2);

        Long archeryId = choice.getOptions().get(0).getId();
        assertThat(featureTree.removeFeature(clazz, archeryId)).isNull();
        clazz = reload(classId);
        assertThat(byKind(clazz, FeatureKind.CHOICE).getOptions()).extracting(Feature::getName).containsExactly("Defense");
        assertThat(entityManager.find(Feature.class, archeryId)).isNull();

        assertThat(featureTree.removeFeature(clazz, choiceId)).isNull();
        clazz = reload(classId);
        assertThat(clazz.getFeatures()).extracting(Feature::getKind).containsExactly(FeatureKind.SUBCLASS_SELECTION);
        assertThat(entityManager.find(Feature.class, choiceId)).isNull();
    }

    @Test
    void aCopiedClassWithAChoiceAndASubclassSelectionPersists() {
        CharacterClass source = entityManager.persist(new CharacterClass(null, null, "Flush Source", new ArrayList<>()));
        featureTree.addFeature(source, request(FeatureKind.CHOICE, "Fighting Style", 1, List.of(new PickCountRowDTO(1, 1))));
        featureTree.addFeature(source, request(FeatureKind.SUBCLASS_SELECTION, "Martial Archetype", 3, null));
        source = reload(source.getId());
        featureTree.addOption(source, byKind(source, FeatureKind.CHOICE).getId(), new OptionRequestDTO("Archery", "+2 ranged.", null, null));
        source = reload(source.getId());

        CharacterClass copy = entityManager.persist(classCopier.copy(source, null, "Flush Copy"));
        CharacterClass reloaded = reload(copy.getId());

        Feature choice = byKind(reloaded, FeatureKind.CHOICE);
        assertThat(choice.getOptions()).singleElement().satisfies(o -> {
            assertThat(o.getName()).isEqualTo("Archery");
            assertThat(o.getParentFeature().getId()).isEqualTo(choice.getId());
        });
        assertThat(choice.getPickCounts()).extracting(FeaturePickCount::getPicks).containsExactly(1);
        assertThat(byKind(reloaded, FeatureKind.SUBCLASS_SELECTION).getCharacterClass().getId()).isEqualTo(reloaded.getId());
    }
}
