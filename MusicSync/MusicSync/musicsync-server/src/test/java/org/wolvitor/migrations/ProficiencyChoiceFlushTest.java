package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.wolvitor.CharacterSheet.entities.SkillDefinition;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeatureSelectionValue;
import org.wolvitor.Classes.services.ActionPassiveRules;
import org.wolvitor.Classes.services.FeatureTreeOperations;
import org.wolvitor.Classes.services.SubclassCatalog;
import org.wolvitor.dtos.Classes.FeatureRequestDTO;
import org.wolvitor.dtos.Classes.PickCountRowDTO;
import org.wolvitor.enums.ClassScope;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.ProficencyLevel;
import org.wolvitor.enums.ProficiencyCategory;
import org.wolvitor.enums.SelectionType;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Character creation B2: the proficiency-choice fields written through
// FeatureTreeOperations and flushed against the real V37 schema -- an edit
// that replaces the allowed list must not trip a constraint (Hibernate
// inserts the new rows before it deletes the orphaned old ones).
@Import({FeatureTreeOperations.class, ActionPassiveRules.class, SubclassCatalog.class})
class ProficiencyChoiceFlushTest extends PostgresMigrationTestBase {

    @Autowired
    private FeatureTreeOperations featureTree;
    @Autowired
    private TestEntityManager entityManager;

    private SkillDefinition skill(String name) {
        SkillDefinition skill = new SkillDefinition();
        skill.setName(name);
        return entityManager.persist(skill);
    }

    private static FeatureRequestDTO request(ProficiencyCategory category) {
        FeatureRequestDTO r = new FeatureRequestDTO(1, "Choice description", null, null);
        r.setName("Proficiencies");
        r.setKind(FeatureKind.CHOICE);
        r.setSelectionType(SelectionType.PROFICIENCY);
        r.setProficiencyCategory(category);
        r.setPickCounts(List.of(new PickCountRowDTO(1, 1)));
        return r;
    }

    private CharacterClass reload(Long classId) {
        entityManager.flush();
        entityManager.clear();
        return entityManager.find(CharacterClass.class, classId);
    }

    @Test
    void editingTheAllowedSkillListTwiceReplacesTheRows() {
        SkillDefinition stealth = skill("Flush Stealth");
        SkillDefinition arcana = skill("Flush Arcana");
        SkillDefinition history = skill("Flush History");
        CharacterClass clazz = entityManager.persist(new CharacterClass(null, null, "Flush Rogue", new ArrayList<>()));
        Long classId = clazz.getId();

        FeatureRequestDTO create = request(ProficiencyCategory.SKILL);
        create.setAllowedSkillIds(List.of(stealth.getId(), arcana.getId()));
        create.setProficiencyLevel(ProficencyLevel.EXPERTISE);
        create.setRequiresProficiency(true);
        create.setClassScope(ClassScope.FIRST_CLASS);
        assertThat(featureTree.addFeature(clazz, create)).isNull();
        clazz = reload(classId);
        Long featureId = clazz.getFeatures().get(0).getId();
        assertThat(clazz.getFeatures().get(0).getAllowedValues())
                .extracting(v -> v.getSkillDefinition().getId()).containsExactly(stealth.getId(), arcana.getId());

        // Keeps one skill, drops one, adds one.
        FeatureRequestDTO first = request(ProficiencyCategory.SKILL);
        first.setAllowedSkillIds(List.of(arcana.getId(), history.getId()));
        first.setProficiencyLevel(ProficencyLevel.EXPERTISE);
        first.setClassScope(ClassScope.MULTICLASS);
        assertThat(featureTree.editFeature(clazz, featureId, first)).isNull();
        clazz = reload(classId);
        Feature edited = clazz.getFeatures().get(0);
        assertThat(edited.getAllowedValues())
                .extracting(v -> v.getSkillDefinition().getId()).containsExactly(arcana.getId(), history.getId());
        assertThat(edited.getClassScope()).isEqualTo(ClassScope.MULTICLASS);
        assertThat(edited.isRequiresProficiency()).isFalse();

        // Back to a different single skill, then cleared.
        FeatureRequestDTO second = request(ProficiencyCategory.SKILL);
        second.setAllowedSkillIds(List.of(stealth.getId()));
        assertThat(featureTree.editFeature(clazz, featureId, second)).isNull();
        clazz = reload(classId);
        edited = clazz.getFeatures().get(0);
        assertThat(edited.getAllowedValues())
                .extracting(v -> v.getSkillDefinition().getId()).containsExactly(stealth.getId());
        assertThat(edited.getProficiencyLevel()).isNull();
        assertThat(edited.getClassScope()).isNull();

        assertThat(featureTree.editFeature(clazz, featureId, request(ProficiencyCategory.SKILL))).isNull();
        clazz = reload(classId);
        assertThat(clazz.getFeatures().get(0).getAllowedValues()).isEmpty();
    }

    @Test
    void editingTheAllowedConstantListTwiceReplacesTheRows() {
        CharacterClass clazz = entityManager.persist(new CharacterClass(null, null, "Flush Bard", new ArrayList<>()));
        Long classId = clazz.getId();

        FeatureRequestDTO create = request(ProficiencyCategory.TOOL);
        create.setAllowedValues(List.of("LUTE", "FLUTE"));
        assertThat(featureTree.addFeature(clazz, create)).isNull();
        clazz = reload(classId);
        Long featureId = clazz.getFeatures().get(0).getId();

        FeatureRequestDTO first = request(ProficiencyCategory.TOOL);
        first.setAllowedValues(List.of("FLUTE", "DRUM"));
        assertThat(featureTree.editFeature(clazz, featureId, first)).isNull();
        clazz = reload(classId);
        assertThat(clazz.getFeatures().get(0).getAllowedValues())
                .extracting(FeatureSelectionValue::getProficiencyValue).containsExactly("FLUTE", "DRUM");

        FeatureRequestDTO second = request(ProficiencyCategory.TOOL);
        second.setAllowedValues(List.of("LYRE"));
        assertThat(featureTree.editFeature(clazz, featureId, second)).isNull();
        clazz = reload(classId);
        assertThat(clazz.getFeatures().get(0).getAllowedValues())
                .extracting(FeatureSelectionValue::getProficiencyValue).containsExactly("LYRE");
    }
}
