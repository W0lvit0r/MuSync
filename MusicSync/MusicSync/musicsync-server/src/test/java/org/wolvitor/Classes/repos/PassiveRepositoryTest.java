package org.wolvitor.Classes.repos;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.ConditionEffect;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.ModificationEffect;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.SpellEffect;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.enums.AdjustableValue;
import org.wolvitor.enums.ConditionEffectMode;
import org.wolvitor.enums.Conditions;
import org.wolvitor.enums.ModificationTargetType;
import org.wolvitor.enums.ModificationType;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SpellAccessType;
import org.wolvitor.enums.ValueSource;

import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class PassiveRepositoryTest {

    @Autowired
    private CharacterClassRepository characterClassRepository;
    @Autowired
    private FeatureRepository featureRepository;
    @Autowired
    private PassiveRepository passiveRepository;
    @Autowired
    private ModificationEffectRepository modificationEffectRepository;
    @Autowired
    private ConditionEffectRepository conditionEffectRepository;
    @Autowired
    private SpellEffectRepository spellEffectRepository;
    @Autowired
    private SpellRepository spellRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private Feature feature() {
        CharacterClass clazz = characterClassRepository.save(new CharacterClass(null, 1L, "Barbarian", new ArrayList<>(), null));
        return featureRepository.save(new Feature(null, clazz, 1, "Unarmored Defense", null, null, new ArrayList<>(), new ArrayList<>()));
    }

    @Test
    void passiveWithZeroEffectsRoundTrips() {
        Passive passive = passiveRepository.save(new Passive(null, feature(), "Unarmored Defense", "AC bonus",
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>()));

        Passive reloaded = passiveRepository.findById(passive.getId()).orElseThrow();

        assertThat(reloaded.getName()).isEqualTo("Unarmored Defense");
        assertThat(reloaded.getModificationEffects()).isEmpty();
        assertThat(reloaded.getConditionEffects()).isEmpty();
        assertThat(reloaded.getSpellEffects()).isEmpty();
    }

    @Test
    void oneOfEachEffectSubtypeRoundTrips() {
        Passive passive = passiveRepository.save(new Passive(null, feature(), "Grab Bag", "one of each",
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>()));

        ModificationEffect modification = new ModificationEffect();
        modification.setPassive(passive);
        modification.setTargetType(ModificationTargetType.ADJUSTABLE_VALUE);
        modification.setAdjustableValue(AdjustableValue.ARMOR_CLASS);
        modification.setType(ModificationType.SET_BASE);
        modification.setValueSource(ValueSource.FLAT);
        modification.setFlatValue(10);
        modification.setLabel("Unarmored Defense");
        modificationEffectRepository.save(modification);

        ConditionEffect condition = new ConditionEffect();
        condition.setPassive(passive);
        condition.setCondition(Conditions.POISONED);
        condition.setMode(ConditionEffectMode.IMMUNE);
        conditionEffectRepository.save(condition);

        Spell spell = new Spell();
        spell.setName("Fire Bolt");
        spell.setLevel(0);
        spellRepository.save(spell);

        SpellEffect spellEffect = new SpellEffect();
        spellEffect.setPassive(passive);
        spellEffect.setSpell(spell);
        spellEffect.setAccessType(SpellAccessType.LIMITED);
        spellEffect.setMaxUses(1);
        spellEffect.setRegainAt(RegainAt.LONG_REST);
        spellEffectRepository.save(spellEffect);

        // Reload from a cleared persistence context: setPassive() above only
        // set the owning-side FK on each Effect -- JPA never auto-syncs the
        // inverse-side Passive.*Effects collections, so without this the
        // in-memory `passive` (same identity as `reloaded`) would still show
        // the empty lists it was constructed with.
        entityManager.flush();
        entityManager.clear();
        Passive reloaded = passiveRepository.findById(passive.getId()).orElseThrow();
        assertThat(reloaded.getModificationEffects()).hasSize(1);
        assertThat(reloaded.getConditionEffects()).hasSize(1);
        assertThat(reloaded.getSpellEffects()).hasSize(1);
        assertThat(reloaded.getSpellEffects().get(0).getSpell().getName()).isEqualTo("Fire Bolt");
    }

    @Test
    void deletingAFeatureCascadesThroughPassivesToEveryEffect() {
        Feature feature = feature();
        Passive passive = passiveRepository.save(new Passive(null, feature, "Unarmored Defense", "AC bonus",
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>()));
        ModificationEffect modification = new ModificationEffect();
        modification.setPassive(passive);
        modification.setTargetType(ModificationTargetType.ADJUSTABLE_VALUE);
        modification.setAdjustableValue(AdjustableValue.ARMOR_CLASS);
        modification.setType(ModificationType.SET_BASE);
        modification.setValueSource(ValueSource.FLAT);
        modification.setFlatValue(10);
        modification.setLabel("Unarmored Defense");
        ModificationEffect savedEffect = modificationEffectRepository.save(modification);
        Long featureId = feature.getId();
        Long passiveId = passive.getId();
        Long effectId = savedEffect.getId();

        // Same reasoning as above: reload the feature from a cleared context
        // so the cascade delete below walks freshly lazy-loaded collections
        // (which will correctly find passive/modification in the DB)
        // instead of the stale, still-empty in-memory ones.
        entityManager.flush();
        entityManager.clear();
        Feature reloadedFeature = featureRepository.findById(featureId).orElseThrow();

        featureRepository.delete(reloadedFeature);

        assertThat(passiveRepository.findById(passiveId)).isEmpty();
        assertThat(modificationEffectRepository.findById(effectId)).isEmpty();
    }
}
