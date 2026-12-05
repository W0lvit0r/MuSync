package org.wolvitor.migrations;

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
import org.wolvitor.CharacterSheet.entities.Class;
import org.wolvitor.CharacterSheet.services.CasterProgressionResolver;
import org.wolvitor.CharacterSheet.services.CharacterUseStateService;
import org.wolvitor.CharacterSheet.services.SpellBudgetCalculator;
import org.wolvitor.CharacterSheet.services.SpellSlotCalculator;
import org.wolvitor.CharacterSheet.services.SpellbookAssembler;
import org.wolvitor.CharacterSheet.services.SpellcastingCalculator;
import org.wolvitor.Classes.entities.Background;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feat;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Passive;
import org.wolvitor.Classes.entities.SpellEffect;
import org.wolvitor.Classes.entities.Species;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Inventory.entities.InventoryItem;
import org.wolvitor.Inventory.services.CharacterInventoryService;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.services.SpellUpcastResolver;
import org.wolvitor.common.entitites.Campaign;
import org.wolvitor.common.entitites.CatalogItem;
import org.wolvitor.common.entitites.SettingsEntity;
import org.wolvitor.common.entitites.User;
import org.wolvitor.dtos.CharacterSheet.GrantedSpellDTO;
import org.wolvitor.dtos.CharacterSheet.RestRequestDTO;
import org.wolvitor.dtos.CharacterSheet.SpellbookDTO;
import org.wolvitor.dtos.CharacterSheet.UseStateRequestDTO;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.FeatureKind;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.RegainAt;
import org.wolvitor.enums.SpellAccessType;
import org.wolvitor.enums.SpellSchool;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

// Task 4 (E2 sheet-parity backend plan): `granted` -- spells a character has
// through a feature or an attuned item's passive, distinct from the
// character's own CharacterSpell rows in `prepared`/`available`. Testcontainers,
// real Postgres -- same base as SubclassBudgetTest/CharacterUseStateServiceTest,
// because the walk reads real Feature/Passive/SpellEffect trees and the
// use-state map off persisted CharacterUseState rows.
// M6 pulls in CharacterUseStateService/CharacterInventoryService too, so the
// use-state seam test below can drive setUseState/rest through the SERVICE
// rather than writing CharacterUseState rows directly.
@Import({SpellbookAssembler.class, SpellSlotCalculator.class, SpellBudgetCalculator.class,
        SpellcastingCalculator.class, CasterProgressionResolver.class, SpellUpcastResolver.class,
        CharacterUseStateService.class, CharacterInventoryService.class, org.wolvitor.CharacterSheet.derived.SheetCalculator.class,
        org.wolvitor.Spells.services.ClassSpellLists.class})
// M8: this @Import set is unique among the Postgres-backed test classes (see
// CharacterUseStateServiceTest, which shares the same reasoning), so it gets
// its own cached Spring context and its own HikariCP pool alongside every
// other one that stays open for the rest of the suite -- capped the same way
// FeatTreeFlushTest caps its own.
@TestPropertySource(properties = {
        "spring.datasource.hikari.maximum-pool-size=3",
        "spring.datasource.hikari.minimum-idle=1"
})
class SpellbookGrantedSpellsTest extends PostgresMigrationTestBase {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private SpellbookAssembler spellbookAssembler;
    @Autowired
    private CharacterUseStateService characterUseStateService;

    private User dm;
    private Campaign campaign;

    @BeforeEach
    void seedCampaign() {
        dm = entityManager.persist(new User(null, "DM", "dm@granted-spells.invalid", null, null, true, null, null));
        campaign = entityManager.persist(new Campaign("Granted Spells Campaign", "code-granted-spells",
                new ArrayList<>(List.of(dm)), dm, Collections.emptyList(),
                new SettingsEntity(null, "Granted Spells Campaign", false)));
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private Character character(String name) {
        Character character = new Character();
        character.setCampaignId(campaign.getId());
        character.setOwnerId(dm.getId());
        character.setName(name);
        return entityManager.persist(character);
    }

    private Spell spell(String name, int level) {
        Spell spell = new Spell(null, campaign.getId(), name, level, SpellSchool.EVOCATION, CastingTime.ACTION, 1,
                RangeType.RANGED, 60, null, null, null, true, true, false, null, false, false, 0,
                DurationUnit.INSTANTANEOUS, "A test spell.", "");
        return entityManager.persist(spell);
    }

    // A GRANTED feature at `level`, with one Passive carrying one SpellEffect
    // for `spell`. `owner` sets the ONE owner column (characterClass/
    // subclass/species/feat) BEFORE the first persist -- Feature uses
    // IDENTITY generation, so persist() inserts immediately, and the
    // features_single_owner CHECK constraint rejects a row with none set.
    private Feature featureWithSpellEffect(int level, String featureName, String passiveName, SpellEffect effect,
                                           Consumer<Feature> owner) {
        Feature feature = new Feature(null, null, level, "d", null, null, new ArrayList<>(), new ArrayList<>());
        feature.setName(featureName);
        feature.setKind(FeatureKind.GRANTED);
        owner.accept(feature);
        entityManager.persist(feature);

        Passive passive = new Passive(null, feature, passiveName, "d", new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>());
        entityManager.persist(passive);
        effect.setPassive(passive);
        entityManager.persist(effect);
        return feature;
    }

    private SpellEffect permanentEffect(Spell spell) {
        SpellEffect effect = new SpellEffect();
        effect.setSpell(spell);
        effect.setAccessType(SpellAccessType.PERMANENT);
        return effect;
    }

    private SpellEffect alwaysPreparedEffect(Spell spell) {
        SpellEffect effect = new SpellEffect();
        effect.setSpell(spell);
        effect.setAccessType(SpellAccessType.ALWAYS_PREPARED);
        return effect;
    }

    private SpellEffect limitedEffect(Spell spell, int maxUses, RegainAt regainAt) {
        SpellEffect effect = new SpellEffect();
        effect.setSpell(spell);
        effect.setAccessType(SpellAccessType.LIMITED);
        effect.setMaxUses(maxUses);
        effect.setRegainAt(regainAt);
        return effect;
    }

    private SpellEffect expandedListEffect(Spell spell) {
        SpellEffect effect = new SpellEffect();
        effect.setSpell(spell);
        effect.setAccessType(SpellAccessType.EXPANDED_LIST);
        return effect;
    }

    private void useState(Character character, SpellEffect effect, CharacterFeat characterFeat, int used) {
        entityManager.persist(new CharacterUseState(null, character, null, effect, characterFeat, used));
    }

    private GrantedSpellDTO grantedRowFor(SpellbookDTO book, String spellName) {
        return book.getGranted().stream()
                .filter(row -> spellName.equals(row.getSpellName()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no granted row for " + spellName + ": " + book.getGranted()));
    }

    // --- scenario 1: subclass feature, ALWAYS_PREPARED --------------------

    @Test
    void subclassFeatureAlwaysPreparedEffectAppearsWithSubclassSourceName() {
        Character pc = character("Subclass Caster");
        CharacterClass wizard = entityManager.persist(new CharacterClass(null, null, "Wizard", new ArrayList<>()));
        Subclass lore = entityManager.persist(new Subclass(null, wizard, null, "Lore"));
        Spell subclassSpell = spell("Subclass Spell", 2);
        Feature subclassFeature = featureWithSpellEffect(3, "Subclass Feature", "Subclass Passive",
                alwaysPreparedEffect(subclassSpell), f -> f.setSubclass(lore));

        Class entry = new Class();
        entry.setCharacter(pc);
        entry.setName(wizard.getName());
        entry.setLinkedClass(wizard);
        entry.setLinkedSubclass(lore);
        entry.setLevel(3);
        entityManager.persist(entry);
        flushAndClear();

        SpellbookDTO book = spellbookAssembler.assemble(entityManager.find(Character.class, pc.getId()), dm);

        assertThat(book.getGranted()).hasSize(1);
        GrantedSpellDTO row = grantedRowFor(book, "Subclass Spell");
        assertThat(row.getSourceName()).isEqualTo("Lore");
        assertThat(row.getFeatureName()).isEqualTo("Subclass Feature");
        assertThat(row.getAccessType()).isEqualTo(SpellAccessType.ALWAYS_PREPARED);
        assertThat(row.getUseCost()).isEqualTo(1);
        assertThat(row.getMaxUses()).isNull();
        assertThat(row.getRegainAt()).isNull();
        assertThat(row.getUsed()).isNull();
        assertThat(row.getCharacterFeatId()).isNull();
        // I1a: a feature-sourced row carries its owning Feature's id.
        assertThat(row.getFeatureId()).isEqualTo(subclassFeature.getId());

        // Budget honesty: a granted row never joins `prepared`.
        assertThat(book.getPrepared()).noneMatch(entry2 -> "Subclass Spell".equals(entry2.getSpell().getName()));
    }

    // --- scenario 2: species feature, LIMITED, picks up used state --------

    @Test
    void speciesFeatureLimitedEffectCarriesUsesAndPicksUpUsedState() {
        Character pc = character("Species Caster");
        Species elf = entityManager.persist(new Species(null, null, null, "Elf"));
        Spell speciesSpell = spell("Species Spell", 1);
        SpellEffect effect = limitedEffect(speciesSpell, 2, RegainAt.LONG_REST);
        Feature speciesFeature = featureWithSpellEffect(1, "Species Feature", "Species Passive", effect,
                f -> f.setSpecies(elf));
        pc.setLinkedSpecies(elf);
        entityManager.persist(pc);
        useState(pc, effect, null, 1);
        flushAndClear();

        SpellbookDTO book = spellbookAssembler.assemble(entityManager.find(Character.class, pc.getId()), dm);

        assertThat(book.getGranted()).hasSize(1);
        GrantedSpellDTO row = grantedRowFor(book, "Species Spell");
        assertThat(row.getSourceName()).isEqualTo("Elf");
        assertThat(row.getFeatureName()).isEqualTo("Species Feature");
        assertThat(row.getAccessType()).isEqualTo(SpellAccessType.LIMITED);
        assertThat(row.getMaxUses()).isEqualTo(2);
        assertThat(row.getRegainAt()).isEqualTo(RegainAt.LONG_REST);
        assertThat(row.getUseCost()).isEqualTo(1);
        assertThat(row.getUsed()).isEqualTo(1);
        // I1a: a feature-sourced row carries its owning Feature's id.
        assertThat(row.getFeatureId()).isEqualTo(speciesFeature.getId());
    }

    // --- Part C2: a background part's spell effect --------------------------

    @Test
    void spellEffectOnABackgroundPartIsGranted() {
        Character pc = character("Background Caster");
        Background sage = new Background();
        sage.setName("Sage");
        entityManager.persist(sage);
        SpellEffect effect = limitedEffect(spell("Background Spell", 1), 2, RegainAt.LONG_REST);
        Feature part = featureWithSpellEffect(1, "Background Part", "Background Passive", effect,
                f -> f.setBackground(sage));
        pc.setLinkedBackground(sage);
        entityManager.persist(pc);
        flushAndClear();

        SpellbookDTO book = spellbookAssembler.assemble(entityManager.find(Character.class, pc.getId()), dm);

        assertThat(book.getGranted()).hasSize(1);
        GrantedSpellDTO row = grantedRowFor(book, "Background Spell");
        assertThat(row.getSourceName()).isEqualTo("Sage");
        assertThat(row.getFeatureName()).isEqualTo("Background Part");
        assertThat(row.getFeatureId()).isEqualTo(part.getId());
        assertThat(row.getMaxUses()).isEqualTo(2);
    }

    // --- scenario 3: feat effect, characterFeatId + per-copy used ---------

    @Test
    void featEffectCarriesCharacterFeatIdAndPerCopyUsed() {
        Character pc = character("Feat Caster");
        Feat warCaster = entityManager.persist(new Feat(null, null, "War Caster"));
        warCaster.setRepeatable(true);
        Spell featSpell = spell("Feat Spell", 0);
        SpellEffect effect = limitedEffect(featSpell, 1, RegainAt.SHORT_REST);
        Feature featFeature = featureWithSpellEffect(1, "Feat Part", "Feat Passive", effect,
                f -> f.setFeat(warCaster));

        CharacterFeat copyOne = entityManager.persist(new CharacterFeat(null, pc, warCaster.getName(), warCaster, 0));
        CharacterFeat copyTwo = entityManager.persist(new CharacterFeat(null, pc, warCaster.getName(), warCaster, 1));
        useState(pc, effect, copyOne, 1);
        // copyTwo deliberately has no use-state row: never spent, used == null.
        flushAndClear();

        SpellbookDTO book = spellbookAssembler.assemble(entityManager.find(Character.class, pc.getId()), dm);

        List<GrantedSpellDTO> rows = book.getGranted().stream()
                .filter(row -> "Feat Spell".equals(row.getSpellName()))
                .toList();
        assertThat(rows).hasSize(2);
        assertThat(rows).allSatisfy(row -> {
            assertThat(row.getSourceName()).isEqualTo("War Caster");
            assertThat(row.getFeatureName()).isEqualTo("Feat Part");
            assertThat(row.getMaxUses()).isEqualTo(1);
            assertThat(row.getRegainAt()).isEqualTo(RegainAt.SHORT_REST);
        });
        assertThat(rows).extracting(GrantedSpellDTO::getCharacterFeatId)
                .containsExactlyInAnyOrder(copyOne.getId(), copyTwo.getId());
        GrantedSpellDTO rowOne = rows.stream().filter(row -> row.getCharacterFeatId().equals(copyOne.getId()))
                .findFirst().orElseThrow();
        GrantedSpellDTO rowTwo = rows.stream().filter(row -> row.getCharacterFeatId().equals(copyTwo.getId()))
                .findFirst().orElseThrow();
        assertThat(rowOne.getUsed()).isEqualTo(1);
        assertThat(rowTwo.getUsed()).isNull();
        // I1a: both copies' rows carry the SAME owning Feature's id -- the
        // per-copy split is characterFeatId's job, not featureId's.
        assertThat(rowOne.getFeatureId()).isEqualTo(featFeature.getId());
        assertThat(rowTwo.getFeatureId()).isEqualTo(featFeature.getId());
    }

    // --- scenario 4: item passive, attunement gate -------------------------

    @Test
    void unattunedItemPassiveDoesNotAppearAttunedOneDoes() {
        Character pc = character("Item Caster");
        CatalogItem item = entityManager.persist(
                new CatalogItem(null, "Ring of Spell Storing", "d", null, null, 1.0));
        item.setAttunable(true);
        Spell itemSpell = spell("Item Spell", 0);
        Passive passive = new Passive(null, null, "Item Passive", "d", new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>());
        passive.setCatalogItem(item);
        passive.setRequiresAttunement(true);
        entityManager.persist(passive);
        SpellEffect effect = permanentEffect(itemSpell);
        effect.setPassive(passive);
        entityManager.persist(effect);

        InventoryItem unattuned = new InventoryItem(null, campaign.getId(), dm.getId(), item, 1);
        unattuned.setCharacterId(pc.getId());
        unattuned.setStackable(false);
        unattuned.setAttuned(false);
        entityManager.persist(unattuned);

        InventoryItem attuned = new InventoryItem(null, campaign.getId(), dm.getId(), item, 1);
        attuned.setCharacterId(pc.getId());
        attuned.setStackable(false);
        attuned.setAttuned(true);
        entityManager.persist(attuned);
        flushAndClear();

        SpellbookDTO book = spellbookAssembler.assemble(entityManager.find(Character.class, pc.getId()), dm);

        assertThat(book.getGranted()).hasSize(1);
        GrantedSpellDTO row = grantedRowFor(book, "Item Spell");
        assertThat(row.getSourceName()).isEqualTo("Ring of Spell Storing");
        assertThat(row.getFeatureName()).isEqualTo("Item Passive");
        assertThat(row.getAccessType()).isEqualTo(SpellAccessType.PERMANENT);
        assertThat(row.getCharacterFeatId()).isNull();
        // I1a: an item-owned passive has no owning Feature.
        assertThat(row.getFeatureId()).isNull();
    }

    // --- scenario 5: level gate ---------------------------------------------

    @Test
    void featureAboveClassEntryLevelDoesNotAppear() {
        Character pc = character("Level Gated Caster");
        CharacterClass fighter = entityManager.persist(new CharacterClass(null, null, "Fighter", new ArrayList<>()));
        Spell lowSpell = spell("Low Level Spell", 0);
        Spell highSpell = spell("High Level Spell", 3);
        featureWithSpellEffect(1, "Low Level Feature", "Low Level Passive",
                permanentEffect(lowSpell), f -> f.setCharacterClass(fighter));
        featureWithSpellEffect(5, "High Level Feature", "High Level Passive",
                permanentEffect(highSpell), f -> f.setCharacterClass(fighter));

        Class entry = new Class();
        entry.setCharacter(pc);
        entry.setName(fighter.getName());
        entry.setLinkedClass(fighter);
        entry.setLevel(3);
        entityManager.persist(entry);
        flushAndClear();

        SpellbookDTO book = spellbookAssembler.assemble(entityManager.find(Character.class, pc.getId()), dm);

        assertThat(book.getGranted()).extracting(GrantedSpellDTO::getSpellName).containsExactly("Low Level Spell");
    }

    // --- scenario 6: EXPANDED_LIST row shape + cross-source ordering ------

    // Pins EXPANDED_LIST alongside PERMANENT/ALWAYS_PREPARED for the
    // null-fields rule (D5: "Both behave like PERMANENT for maxUses/
    // regainAt/useCost"). The two effects deliberately share ONE spell name
    // across TWO different sources (a class feature and a species feature),
    // so `granted`'s order falls through past spellName to its tiebreak --
    // spellEffectId, ascending -- closing that ordering gap too.
    @Test
    void expandedListEffectHasNullUsesAndOrdersAcrossSourcesBySpellEffectIdOnNameTie() {
        Character pc = character("Expanded List Caster");

        CharacterClass cleric = entityManager.persist(new CharacterClass(null, null, "Cleric", new ArrayList<>()));
        Spell tiedSpell = spell("Tied Spell", 1);
        SpellEffect classEffect = permanentEffect(tiedSpell);
        featureWithSpellEffect(1, "Class Feature", "Class Passive", classEffect, f -> f.setCharacterClass(cleric));

        Class entry = new Class();
        entry.setCharacter(pc);
        entry.setName(cleric.getName());
        entry.setLinkedClass(cleric);
        entry.setLevel(2);
        entityManager.persist(entry);

        Species gnome = entityManager.persist(new Species(null, null, null, "Gnome"));
        SpellEffect speciesEffect = expandedListEffect(tiedSpell);
        featureWithSpellEffect(1, "Species Feature", "Species Passive", speciesEffect, f -> f.setSpecies(gnome));
        pc.setLinkedSpecies(gnome);
        entityManager.persist(pc);
        flushAndClear();

        SpellbookDTO book = spellbookAssembler.assemble(entityManager.find(Character.class, pc.getId()), dm);

        assertThat(book.getGranted()).hasSize(2);
        assertThat(book.getGranted()).allSatisfy(row -> assertThat(row.getSpellName()).isEqualTo("Tied Spell"));
        assertThat(book.getGranted()).extracting(GrantedSpellDTO::getSpellEffectId).isSorted();

        GrantedSpellDTO expandedRow = book.getGranted().stream()
                .filter(row -> row.getAccessType() == SpellAccessType.EXPANDED_LIST)
                .findFirst().orElseThrow();
        assertThat(expandedRow.getSourceName()).isEqualTo("Gnome");
        assertThat(expandedRow.getFeatureName()).isEqualTo("Species Feature");
        assertThat(expandedRow.getUseCost()).isEqualTo(1);
        assertThat(expandedRow.getMaxUses()).isNull();
        assertThat(expandedRow.getRegainAt()).isNull();
        assertThat(expandedRow.getUsed()).isNull();
        assertThat(expandedRow.getCharacterFeatId()).isNull();
    }

    // --- M1: two attuned copies of one item dedupe to one row -------------

    @Test
    void twoAttunedCopiesOfSameItemProduceOneGrantedRow() {
        Character pc = character("Duplicate Item Caster");
        CatalogItem item = entityManager.persist(
                new CatalogItem(null, "Cloak of Sparks", "d", null, null, 1.0));
        item.setAttunable(true);
        Spell itemSpell = spell("Spark Bolt", 0);
        Passive passive = new Passive(null, null, "Spark Passive", "d", new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>());
        passive.setCatalogItem(item);
        passive.setRequiresAttunement(true);
        entityManager.persist(passive);
        SpellEffect effect = permanentEffect(itemSpell);
        effect.setPassive(passive);
        entityManager.persist(effect);

        InventoryItem copyOne = new InventoryItem(null, campaign.getId(), dm.getId(), item, 1);
        copyOne.setCharacterId(pc.getId());
        copyOne.setStackable(false);
        copyOne.setAttuned(true);
        entityManager.persist(copyOne);

        InventoryItem copyTwo = new InventoryItem(null, campaign.getId(), dm.getId(), item, 1);
        copyTwo.setCharacterId(pc.getId());
        copyTwo.setStackable(false);
        copyTwo.setAttuned(true);
        entityManager.persist(copyTwo);
        flushAndClear();

        SpellbookDTO book = spellbookAssembler.assemble(entityManager.find(Character.class, pc.getId()), dm);

        // First attuned copy wins -- the walk never produces a second row
        // for the same spellEffectId.
        assertThat(book.getGranted()).hasSize(1);
        GrantedSpellDTO row = grantedRowFor(book, "Spark Bolt");
        assertThat(row.getSourceName()).isEqualTo("Cloak of Sparks");
        assertThat(row.getSpellEffectId()).isEqualTo(effect.getId());
    }

    // --- M2: a legacy null-spell effect is skipped, not thrown -------------

    @Test
    void reachableFeatureWithNullSpellEffectProducesNoRowAndNoException() {
        Character pc = character("Null Spell Caster");
        CharacterClass barbarian = entityManager.persist(new CharacterClass(null, null, "Barbarian", new ArrayList<>()));
        SpellEffect nullSpellEffect = new SpellEffect();
        nullSpellEffect.setAccessType(SpellAccessType.PERMANENT);
        featureWithSpellEffect(1, "Legacy Feature", "Legacy Passive", nullSpellEffect,
                f -> f.setCharacterClass(barbarian));

        Class entry = new Class();
        entry.setCharacter(pc);
        entry.setName(barbarian.getName());
        entry.setLinkedClass(barbarian);
        entry.setLevel(1);
        entityManager.persist(entry);
        flushAndClear();

        SpellbookDTO book = spellbookAssembler.assemble(entityManager.find(Character.class, pc.getId()), dm);

        assertThat(book.getGranted()).isEmpty();
    }

    // --- M6: use-state set/rest through the SERVICE, read back off the -----
    // --- spellbook (not through the repository) -----------------------------

    @Test
    void useStateSetThroughServiceReflectsOnSpellbookAndRestClearsIt() {
        Character pc = character("Use State Seam Caster");
        CharacterClass wizard = entityManager.persist(new CharacterClass(null, null, "Wizard", new ArrayList<>()));
        Spell seamSpell = spell("Seam Spell", 1);
        SpellEffect effect = limitedEffect(seamSpell, 2, RegainAt.LONG_REST);
        featureWithSpellEffect(1, "Seam Feature", "Seam Passive", effect, f -> f.setCharacterClass(wizard));

        Class entry = new Class();
        entry.setCharacter(pc);
        entry.setName(wizard.getName());
        entry.setLinkedClass(wizard);
        entry.setLevel(1);
        entityManager.persist(entry);
        flushAndClear();

        UseStateRequestDTO setRequest = new UseStateRequestDTO();
        setRequest.setSpellEffectId(effect.getId());
        setRequest.setUsed(1);
        ResponseEntity<?> setResponse =
                characterUseStateService.setUseState(campaign.getId(), dm.getId(), pc.getId(), setRequest);
        assertThat(setResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        flushAndClear();

        SpellbookDTO afterUse = spellbookAssembler.assemble(entityManager.find(Character.class, pc.getId()), dm);
        assertThat(grantedRowFor(afterUse, "Seam Spell").getUsed()).isEqualTo(1);

        RestRequestDTO restRequest = new RestRequestDTO();
        restRequest.setRestType(RegainAt.LONG_REST);
        ResponseEntity<?> restResponse =
                characterUseStateService.rest(campaign.getId(), dm.getId(), pc.getId(), restRequest);
        assertThat(restResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        flushAndClear();

        SpellbookDTO afterRest = spellbookAssembler.assemble(entityManager.find(Character.class, pc.getId()), dm);
        assertThat(grantedRowFor(afterRest, "Seam Spell").getUsed()).isNull();
    }
}
