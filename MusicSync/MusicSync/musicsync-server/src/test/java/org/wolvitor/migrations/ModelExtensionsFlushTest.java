package org.wolvitor.migrations;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.wolvitor.CharacterSheet.entities.ClassSpellBudget;
import org.wolvitor.Classes.entities.Action;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Damage;
import org.wolvitor.Classes.entities.DamageScalingRow;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.FeatureUseRow;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.enums.Ability;
import org.wolvitor.enums.ActionType;
import org.wolvitor.enums.DamageDie;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.UsesSource;

import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

// Task 3 (model-extensions): the uses formula fields + feature_use_rows on
// Feature, damage_scaling_rows on Damage, use_cost on Action/SpellEffect,
// and ClassSpellBudget's subclass scope -- flushed against the real V32
// schema, same pattern as FeatureKindsFlushTest.
class ModelExtensionsFlushTest extends PostgresMigrationTestBase {

    @Autowired
    private TestEntityManager entityManager;

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void useFormulaAndRowsRoundTrip() {
        CharacterClass clazz = entityManager.persist(new CharacterClass(null, null, "Flush Monk", new ArrayList<>()));
        Feature feature = new Feature();
        feature.setCharacterClass(clazz);
        feature.setName("Ki");
        feature.setLevel(2);
        feature.setDescription("Ki points.");
        feature.setUsesSource(UsesSource.ABILITY_MODIFIER);
        feature.setUsesAbility(Ability.CHA);
        feature.setUsesFlat(1);
        feature.setRegainAt(RegainAt.LONG_REST);
        feature.setActions(new ArrayList<>());
        feature.setPassives(new ArrayList<>());
        feature.getUseRows().add(new FeatureUseRow(null, feature, 17, null));
        feature.getUseRows().add(new FeatureUseRow(null, feature, 3, 2));
        clazz.getFeatures().add(feature);

        Long classId = clazz.getId();
        flushAndClear();

        CharacterClass reloaded = entityManager.find(CharacterClass.class, classId);
        Feature reloadedFeature = reloaded.getFeatures().get(0);
        assertThat(reloadedFeature.getUsesSource()).isEqualTo(UsesSource.ABILITY_MODIFIER);
        assertThat(reloadedFeature.getUsesAbility()).isEqualTo(Ability.CHA);
        assertThat(reloadedFeature.getUsesFlat()).isEqualTo(1);
        assertThat(reloadedFeature.getRegainAt()).isEqualTo(RegainAt.LONG_REST);
        assertThat(reloadedFeature.hasUses()).isTrue();
        assertThat(reloadedFeature.getUseRows()).extracting(FeatureUseRow::getLevel).containsExactly(3, 17);
        assertThat(reloadedFeature.getUseRows()).extracting(FeatureUseRow::getMaxUses).containsExactly(2, null);
    }

    @Test
    void legacyConstructorMapsMaxUsesToFlatFormula() {
        Feature feature = new Feature(null, null, 1, "desc", 2, RegainAt.LONG_REST,
                new ArrayList<>(), new ArrayList<>());
        assertEquals(UsesSource.FLAT, feature.getUsesSource());
        assertEquals(2, feature.getUsesFlat());
        Feature noUses = new Feature(null, null, 1, "desc", null, null,
                new ArrayList<>(), new ArrayList<>());
        assertNull(noUses.getUsesSource());
    }

    @Test
    void damageScalingRowsRoundTrip() {
        CharacterClass clazz = entityManager.persist(new CharacterClass(null, null, "Flush Sorcerer", new ArrayList<>()));
        Feature feature = new Feature();
        feature.setCharacterClass(clazz);
        feature.setName("Firebolt");
        feature.setLevel(1);
        feature.setDescription("Ranged spell attack.");
        feature.setActions(new ArrayList<>());
        feature.setPassives(new ArrayList<>());
        clazz.getFeatures().add(feature);

        Action action = new Action(null, feature, ActionType.ACTION, true, "A ranged spell attack.",
                null, Ability.CHA, 120, null, null, new ArrayList<>());
        action.setName("Fire Bolt");
        feature.getActions().add(action);

        Damage damage = new Damage(null, action, DamageDie.D10, 1, null, null);
        damage.getScalingRows().add(new DamageScalingRow(null, damage, 5, 3, null, null));
        damage.getScalingRows().add(new DamageScalingRow(null, damage, 3, 2, null, null));
        action.setDamages(new ArrayList<>());
        action.getDamages().add(damage);

        Long classId = clazz.getId();
        flushAndClear();

        CharacterClass reloaded = entityManager.find(CharacterClass.class, classId);
        Damage reloadedDamage = reloaded.getFeatures().get(0).getActions().get(0).getDamages().get(0);
        assertThat(reloadedDamage.getScalingRows()).extracting(DamageScalingRow::getClassLevel).containsExactly(3, 5);
        assertThat(reloadedDamage.getScalingRows()).extracting(DamageScalingRow::getAmount).containsExactly(2, 3);
        Long damageId = reloadedDamage.getId();
        Long scalingRowId = reloadedDamage.getScalingRows().get(0).getId();

        // Deleting the Damage cascades its scaling rows away (Damage.scalingRows'
        // own orphanRemoval, not just the pre-existing Action.damages cascade or
        // the DB's ON DELETE CASCADE on damage_scaling_rows.damage_id).
        reloaded.getFeatures().get(0).getActions().get(0).getDamages().clear();
        flushAndClear();
        assertThat(entityManager.find(Damage.class, damageId)).isNull();
        assertThat(entityManager.find(DamageScalingRow.class, scalingRowId)).isNull();
    }

    @Test
    void useCostDefaultsAndBudgetSubclassScope() {
        CharacterClass clazz = entityManager.persist(new CharacterClass(null, null, "Flush Fighter", new ArrayList<>()));
        Feature feature = new Feature();
        feature.setCharacterClass(clazz);
        feature.setName("Second Wind");
        feature.setLevel(1);
        feature.setDescription("Regain hit points.");
        feature.setActions(new ArrayList<>());
        feature.setPassives(new ArrayList<>());
        clazz.getFeatures().add(feature);

        Action action = new Action(null, feature, ActionType.BONUS_ACTION, false, "Regain hit points.",
                null, null, null, null, null, new ArrayList<>());
        action.setName("Second Wind");
        feature.getActions().add(action);

        Subclass subclass = entityManager.persist(new Subclass(null, clazz, null, "Eldritch Knight"));

        ClassSpellBudget withSubclass = new ClassSpellBudget(null, clazz, 3, 2, null);
        withSubclass.setSubclass(subclass);
        withSubclass = entityManager.persist(withSubclass);
        ClassSpellBudget withoutSubclass = entityManager.persist(new ClassSpellBudget(null, clazz, 4, 2, null));

        Long classId = clazz.getId();
        Long withSubclassId = withSubclass.getId();
        Long withoutSubclassId = withoutSubclass.getId();
        flushAndClear();

        CharacterClass reloaded = entityManager.find(CharacterClass.class, classId);
        assertThat(reloaded.getFeatures().get(0).getActions().get(0).getUseCost()).isEqualTo(1);

        ClassSpellBudget reloadedWithout = entityManager.find(ClassSpellBudget.class, withoutSubclassId);
        assertThat(reloadedWithout.getSubclass()).isNull();

        ClassSpellBudget reloadedWith = entityManager.find(ClassSpellBudget.class, withSubclassId);
        assertThat(reloadedWith.getSubclass().getId()).isEqualTo(subclass.getId());
    }
}
