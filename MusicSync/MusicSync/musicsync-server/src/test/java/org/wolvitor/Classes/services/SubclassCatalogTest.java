package org.wolvitor.Classes.services;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.wolvitor.Classes.entities.CharacterClass;
import org.wolvitor.Classes.entities.Feature;
import org.wolvitor.Classes.entities.Subclass;
import org.wolvitor.Classes.repos.CharacterClassRepository;
import org.wolvitor.enums.FeatureKind;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

// SubclassCatalog (Subclasses D8-D10, D16): the effective-set rules across
// a global class and the homebrew class that replaces it, plus the name
// clash and exact-lookup rules built on top of that set.
@DataJpaTest
@Import(SubclassCatalog.class)
class SubclassCatalogTest {

    private static final Long CAMPAIGN_1 = 1L;
    private static final Long CAMPAIGN_2 = 2L;

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private SubclassCatalog catalog;
    @Autowired
    private CharacterClassRepository characterClassRepository;

    private CharacterClass persistClass(Long campaignId, String name) {
        return entityManager.persist(new CharacterClass(null, campaignId, name, new ArrayList<>()));
    }

    private void addSelectionFeature(CharacterClass cls, String name) {
        addSelectionFeature(cls, name, 1);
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

    private void addSubclassFeature(Subclass subclass, String name, int level) {
        Feature feature = new Feature(null, null, level, name + " description", null, null, new ArrayList<>(), new ArrayList<>());
        feature.setName(name);
        feature.setSubclass(subclass);
        entityManager.persist(feature);
    }

    private Subclass reloadSubclass(Long id) {
        return entityManager.find(Subclass.class, id);
    }

    private CharacterClass reload(Long id) {
        return characterClassRepository.findById(id).orElseThrow();
    }

    @Test
    void effectiveSetOfAGlobalClassIsItsGlobalAndThisCampaignsHomebrewSubclasses() {
        CharacterClass globalCleric = persistClass(null, "Cleric");
        addSelectionFeature(globalCleric, "Divine Domain");
        Subclass lifeDomain = persistSubclass(globalCleric, null, "Life Domain");
        Subclass lifeDomainNox = persistSubclass(globalCleric, CAMPAIGN_1, "Life Domain (Nox)");
        persistSubclass(globalCleric, CAMPAIGN_2, "Other");
        entityManager.flush();
        entityManager.clear();
        CharacterClass cleric = reload(globalCleric.getId());

        List<SubclassCatalog.EffectiveSubclass> result = catalog.effectiveSet(cleric, CAMPAIGN_1);

        assertThat(result).extracting(e -> e.subclass().getId())
                .containsExactlyInAnyOrder(lifeDomain.getId(), lifeDomainNox.getId());
        assertThat(result).allSatisfy(e -> assertThat(e.inherited()).isFalse());
    }

    @Test
    void homebrewClassWithoutItsOwnSelectionFeatureOffersOnlyItsOwnSubclasses() {
        CharacterClass globalCleric = persistClass(null, "Cleric");
        addSelectionFeature(globalCleric, "Divine Domain");
        persistSubclass(globalCleric, null, "Life Domain");
        persistSubclass(globalCleric, CAMPAIGN_1, "Life Domain (Nox)");
        CharacterClass homebrewCleric = persistClass(CAMPAIGN_1, "Cleric (Homebrew)");
        homebrewCleric.setReplacesClass(globalCleric);
        Subclass noxDomain = persistSubclass(homebrewCleric, CAMPAIGN_1, "Nox Domain");
        entityManager.flush();
        entityManager.clear();
        CharacterClass homebrew = reload(homebrewCleric.getId());

        List<SubclassCatalog.EffectiveSubclass> result = catalog.effectiveSet(homebrew, CAMPAIGN_1);

        assertThat(result).extracting(e -> e.subclass().getId()).containsExactly(noxDomain.getId());
        assertThat(result).allSatisfy(e -> assertThat(e.inherited()).isFalse());
    }

    @Test
    void homebrewClassWithItsOwnSelectionFeatureAlsoOffersTheGlobalClasssSubclassesAsInherited() {
        CharacterClass globalCleric = persistClass(null, "Cleric");
        addSelectionFeature(globalCleric, "Divine Domain");
        Subclass lifeDomain = persistSubclass(globalCleric, null, "Life Domain");
        Subclass lifeDomainNox = persistSubclass(globalCleric, CAMPAIGN_1, "Life Domain (Nox)");
        CharacterClass homebrewCleric = persistClass(CAMPAIGN_1, "Cleric (Homebrew)");
        homebrewCleric.setReplacesClass(globalCleric);
        addSelectionFeature(homebrewCleric, "Homebrew Divine Domain");
        Subclass noxDomain = persistSubclass(homebrewCleric, CAMPAIGN_1, "Nox Domain");
        entityManager.flush();
        entityManager.clear();
        CharacterClass homebrew = reload(homebrewCleric.getId());

        List<SubclassCatalog.EffectiveSubclass> result = catalog.effectiveSet(homebrew, CAMPAIGN_1);

        assertThat(result).extracting(e -> e.subclass().getId())
                .containsExactlyInAnyOrder(noxDomain.getId(), lifeDomain.getId(), lifeDomainNox.getId());
        assertThat(result).filteredOn(e -> e.subclass().getId().equals(noxDomain.getId()))
                .allSatisfy(e -> assertThat(e.inherited()).isFalse());
        assertThat(result).filteredOn(e -> !e.subclass().getId().equals(noxDomain.getId()))
                .hasSize(2)
                .allSatisfy(e -> assertThat(e.inherited()).isTrue());
    }

    @Test
    void nameProblemChecksClashesAcrossTheEffectiveSetAndTheReplacingClasssOwnSubclasses() {
        CharacterClass globalCleric = persistClass(null, "Cleric");
        addSelectionFeature(globalCleric, "Divine Domain");
        persistSubclass(globalCleric, null, "Life Domain");
        persistSubclass(globalCleric, CAMPAIGN_1, "Life Domain (Nox)");
        CharacterClass homebrewCleric = persistClass(CAMPAIGN_1, "Cleric (Homebrew)");
        homebrewCleric.setReplacesClass(globalCleric);
        addSelectionFeature(homebrewCleric, "Homebrew Divine Domain");
        Subclass noxDomain = persistSubclass(homebrewCleric, CAMPAIGN_1, "Nox Domain");
        entityManager.flush();
        entityManager.clear();
        CharacterClass homebrew = reload(homebrewCleric.getId());
        CharacterClass global = reload(globalCleric.getId());

        Optional<ResponseEntity<?>> inheritedClash =
                catalog.nameProblem(homebrew, CAMPAIGN_1, "  life domain (nox) ", null);
        assertThat(inheritedClash).isPresent();
        assertThat(inheritedClash.get().getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        Optional<ResponseEntity<?>> free = catalog.nameProblem(homebrew, CAMPAIGN_1, "Life Domain (Nox 2)", null);
        assertThat(free).isEmpty();

        Optional<ResponseEntity<?>> globalClashesWithHomebrewsOwn =
                catalog.nameProblem(global, CAMPAIGN_1, "Nox Domain", null);
        assertThat(globalClashesWithHomebrewsOwn).isPresent();

        Optional<ResponseEntity<?>> ownIdExcludesItself =
                catalog.nameProblem(homebrew, CAMPAIGN_1, "Nox Domain", noxDomain.getId());
        assertThat(ownIdExcludesItself).isEmpty();
    }

    @Test
    void findByNameIsExactAndCaseInsensitive() {
        CharacterClass globalCleric = persistClass(null, "Cleric");
        addSelectionFeature(globalCleric, "Divine Domain");
        Subclass lifeDomain = persistSubclass(globalCleric, null, "Life Domain");
        Subclass lifeDomainNox = persistSubclass(globalCleric, CAMPAIGN_1, "Life Domain (Nox)");
        CharacterClass homebrewCleric = persistClass(CAMPAIGN_1, "Cleric (Homebrew)");
        homebrewCleric.setReplacesClass(globalCleric);
        addSelectionFeature(homebrewCleric, "Homebrew Divine Domain");
        entityManager.flush();
        entityManager.clear();
        CharacterClass homebrew = reload(homebrewCleric.getId());

        Optional<SubclassCatalog.EffectiveSubclass> found = catalog.findByName(homebrew, CAMPAIGN_1, "LIFE DOMAIN (NOX)");
        assertThat(found).isPresent();
        assertThat(found.get().subclass().getId()).isEqualTo(lifeDomainNox.getId());

        Optional<SubclassCatalog.EffectiveSubclass> foundGlobal = catalog.findByName(homebrew, CAMPAIGN_1, "Life Domain");
        assertThat(foundGlobal).isPresent();
        assertThat(foundGlobal.get().subclass().getId()).isEqualTo(lifeDomain.getId());

        Optional<SubclassCatalog.EffectiveSubclass> notFound = catalog.findByName(homebrew, CAMPAIGN_1, "Life Domain Nox");
        assertThat(notFound).isEmpty();

        // A strict substring of an existing name must not match either --
        // catches a contains() bug in either direction (query-in-candidate
        // as well as candidate-in-query), unlike the two cases above alone.
        Optional<SubclassCatalog.EffectiveSubclass> substringNotFound = catalog.findByName(homebrew, CAMPAIGN_1, "Life");
        assertThat(substringNotFound).isEmpty();
    }

    // --- minimumFeatureLevel (D6) ---

    @Test
    void minimumFeatureLevelIsTheParentClasssSelectionLevel() {
        CharacterClass globalFighter = persistClass(null, "Fighter");
        addSelectionFeature(globalFighter, "Martial Archetype", 3);
        Subclass champion = persistSubclass(globalFighter, CAMPAIGN_1, "Champion (Nox)");
        entityManager.flush();
        entityManager.clear();

        assertThat(catalog.minimumFeatureLevel(reloadSubclass(champion.getId()))).isEqualTo(3);
    }

    @Test
    void minimumFeatureLevelOfAnInheritedSubclassIsTheReplacingClasssOwnSelectionLevel() {
        CharacterClass globalFighter = persistClass(null, "Fighter");
        addSelectionFeature(globalFighter, "Martial Archetype", 3);
        CharacterClass homebrewFighter = persistClass(CAMPAIGN_1, "Fighter (Homebrew)");
        homebrewFighter.setReplacesClass(globalFighter);
        addSelectionFeature(homebrewFighter, "Homebrew Martial Archetype", 5);
        Subclass campaign1Subclass = persistSubclass(globalFighter, CAMPAIGN_1, "Champion (Nox)");
        Subclass campaign2Subclass = persistSubclass(globalFighter, CAMPAIGN_2, "Champion (Other)");
        entityManager.flush();
        entityManager.clear();

        assertThat(catalog.minimumFeatureLevel(reloadSubclass(campaign1Subclass.getId()))).isEqualTo(5);
        // Campaign 2 has no replacing class: the global selection level stands.
        assertThat(catalog.minimumFeatureLevel(reloadSubclass(campaign2Subclass.getId()))).isEqualTo(3);
    }

    // --- lowestSubclassFeatureLevel (D13) ---

    @Test
    void lowestSubclassFeatureLevelTakesTheMinimumOverTheClasssOwnSubclassesFeatures() {
        CharacterClass warblade = persistClass(CAMPAIGN_1, "Warblade");
        addSelectionFeature(warblade, "Warblade Path", 3);
        Subclass first = persistSubclass(warblade, CAMPAIGN_1, "Iron Path");
        addSubclassFeature(first, "Iron Skin", 7);
        addSubclassFeature(first, "Iron Will", 10);
        Subclass second = persistSubclass(warblade, CAMPAIGN_1, "Storm Path");
        addSubclassFeature(second, "Storm Step", 5);
        persistSubclass(warblade, CAMPAIGN_1, "Empty Path");
        entityManager.flush();
        entityManager.clear();

        assertThat(catalog.lowestSubclassFeatureLevel(reload(warblade.getId()))).contains(5);
    }

    @Test
    void lowestSubclassFeatureLevelIncludesTheInheritedSubclassesOfAReplacingHomebrewClass() {
        CharacterClass globalFighter = persistClass(null, "Fighter");
        addSelectionFeature(globalFighter, "Martial Archetype", 3);
        Subclass globalChampion = persistSubclass(globalFighter, null, "Champion");
        addSubclassFeature(globalChampion, "Improved Critical", 4);
        Subclass campaign1OnGlobal = persistSubclass(globalFighter, CAMPAIGN_1, "Champion (Nox)");
        addSubclassFeature(campaign1OnGlobal, "Nox Critical", 3);
        // Another campaign's subclass is not in campaign 1's set.
        Subclass campaign2OnGlobal = persistSubclass(globalFighter, CAMPAIGN_2, "Champion (Other)");
        addSubclassFeature(campaign2OnGlobal, "Other Critical", 1);
        CharacterClass homebrewFighter = persistClass(CAMPAIGN_1, "Fighter (Homebrew)");
        homebrewFighter.setReplacesClass(globalFighter);
        addSelectionFeature(homebrewFighter, "Homebrew Martial Archetype", 3);
        Subclass own = persistSubclass(homebrewFighter, CAMPAIGN_1, "Nox Archetype");
        addSubclassFeature(own, "Nox Strike", 6);
        entityManager.flush();
        entityManager.clear();

        assertThat(catalog.lowestSubclassFeatureLevel(reload(homebrewFighter.getId()))).contains(3);
    }

    @Test
    void lowestSubclassFeatureLevelIsEmptyWithoutSubclasses() {
        CharacterClass warblade = persistClass(CAMPAIGN_1, "Warblade");
        addSelectionFeature(warblade, "Warblade Path", 3);
        entityManager.flush();
        entityManager.clear();

        assertThat(catalog.lowestSubclassFeatureLevel(reload(warblade.getId()))).isEmpty();
    }

    @Test
    void hasOwnSubclassesReflectsTheClasssOwnSubclasses() {
        CharacterClass withSubclass = persistClass(CAMPAIGN_1, "Warblade");
        addSelectionFeature(withSubclass, "Warblade Path", 3);
        persistSubclass(withSubclass, CAMPAIGN_1, "Iron Path");
        CharacterClass without = persistClass(CAMPAIGN_1, "Spellblade");
        addSelectionFeature(without, "Spellblade Path", 3);
        entityManager.flush();
        entityManager.clear();

        assertThat(catalog.hasOwnSubclasses(reload(withSubclass.getId()))).isTrue();
        assertThat(catalog.hasOwnSubclasses(reload(without.getId()))).isFalse();
    }
}
