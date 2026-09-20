package org.wolvitor.Spells.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellSchool;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class SpellRepositoryTest {

    private static final Sort ORDER = Sort.by(Sort.Order.asc("level"), Sort.Order.asc("name").ignoreCase(), Sort.Order.asc("id"));

    @Autowired
    private SpellRepository spellRepository;

    private Spell spell(Long campaignId, String name, int level, SpellSchool school) {
        return new Spell(null, campaignId, name, level, school, CastingTime.ACTION, 1,
                RangeType.TOUCH, null, AreaOfEffectShape.NONE, null, null,
                true, false, false, null,
                false, false, 0, DurationUnit.INSTANTANEOUS,
                "Description.", "");
    }

    private Spell globalSpell(String name) {
        return spell(null, name, 3, SpellSchool.EVOCATION);
    }

    private Spell homebrewSpell(Long campaignId, String name) {
        return spell(campaignId, name, 1, SpellSchool.EVOCATION);
    }

    private List<String> searchNames(Long campaignId, String name, Integer level, SpellSchool school) {
        return spellRepository.findAll(SpellSpecifications.search(campaignId, name, level, school),
                        PageRequest.of(0, 100, ORDER))
                .map(Spell::getName)
                .getContent();
    }

    @Test
    void existsChecksRespectCampaignScoping() {
        spellRepository.save(globalSpell("Fireball"));
        spellRepository.save(homebrewSpell(1L, "Fireball"));

        assertThat(spellRepository.existsByCampaignIdIsNullAndNameIgnoreCase("fireball")).isTrue();
        assertThat(spellRepository.existsByCampaignIdAndNameIgnoreCase(1L, "fireball")).isTrue();
        assertThat(spellRepository.existsByCampaignIdAndNameIgnoreCase(2L, "fireball")).isFalse();
    }

    @Test
    void findByCampaignIdIsNullAndNameIgnoreCaseNeverReturnsCampaignHomebrew() {
        spellRepository.save(globalSpell("Fireball"));
        spellRepository.save(homebrewSpell(1L, "Homebrew Only"));

        assertThat(spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("fireball"))
                .isPresent()
                .get().extracting(Spell::getCampaignId).isNull();
        // Scoped to campaignId IS NULL, exactly like the exists... check
        // above -- campaign homebrew must never be found (or touched) by
        // the global-spell importer.
        assertThat(spellRepository.findByCampaignIdIsNullAndNameIgnoreCase("homebrew only")).isEmpty();
    }

    @Test
    void findByCampaignIdIsNullOrCampaignIdReturnsGlobalAndCampaignSpellsSorted() {
        spellRepository.save(spell(null, "fireball", 3, SpellSchool.EVOCATION));
        spellRepository.save(spell(1L, "Burning Hands", 1, SpellSchool.EVOCATION));
        spellRepository.save(spell(null, "Acid Splash", 0, SpellSchool.CONJURATION));
        spellRepository.save(spell(1L, "Counterspell", 3, SpellSchool.ABJURATION));
        spellRepository.save(spell(2L, "Other Campaign Spell", 1, SpellSchool.EVOCATION));

        List<Spell> result = spellRepository.findByCampaignIdIsNullOrCampaignId(1L, ORDER);

        assertThat(result).extracting(Spell::getName)
                .containsExactly("Acid Splash", "Burning Hands", "Counterspell", "fireball");
    }

    @Test
    void searchWithoutFiltersReturnsGlobalAndOwnHomebrewOnly() {
        spellRepository.save(globalSpell("Fireball"));
        spellRepository.save(homebrewSpell(1L, "Homebrew Blast"));
        spellRepository.save(homebrewSpell(2L, "Other Campaign Spell"));

        assertThat(searchNames(1L, null, null, null))
                .containsExactly("Homebrew Blast", "Fireball");
    }

    @Test
    void searchFiltersByNameCaseInsensitiveSubstring() {
        spellRepository.save(globalSpell("Fireball"));
        spellRepository.save(globalSpell("Fire Shield"));
        spellRepository.save(globalSpell("Counterspell"));

        assertThat(searchNames(1L, "FIRE", null, null))
                .containsExactly("Fire Shield", "Fireball");
    }

    @Test
    void searchTreatsBlankNameAsNoFilter() {
        spellRepository.save(globalSpell("Fireball"));

        assertThat(searchNames(1L, "   ", null, null)).containsExactly("Fireball");
    }

    @Test
    void searchTreatsLikeWildcardsInNameLiterally() {
        spellRepository.save(globalSpell("Fireball"));
        spellRepository.save(globalSpell("100% Fire"));

        assertThat(searchNames(1L, "%", null, null)).containsExactly("100% Fire");
        assertThat(searchNames(1L, "_", null, null)).isEmpty();
    }

    @Test
    void searchFiltersByLevelAndSchool() {
        spellRepository.save(spell(null, "Fireball", 3, SpellSchool.EVOCATION));
        spellRepository.save(spell(null, "Counterspell", 3, SpellSchool.ABJURATION));
        spellRepository.save(spell(null, "Shield", 1, SpellSchool.ABJURATION));

        assertThat(searchNames(1L, null, 3, null)).containsExactly("Counterspell", "Fireball");
        assertThat(searchNames(1L, null, null, SpellSchool.ABJURATION)).containsExactly("Shield", "Counterspell");
        assertThat(searchNames(1L, null, 3, SpellSchool.ABJURATION)).containsExactly("Counterspell");
    }

    @Test
    void searchPagesSortedResults() {
        spellRepository.save(spell(null, "Charlie", 1, SpellSchool.EVOCATION));
        spellRepository.save(spell(null, "alpha", 1, SpellSchool.EVOCATION));
        spellRepository.save(spell(null, "Bravo", 0, SpellSchool.EVOCATION));

        Page<Spell> first = spellRepository.findAll(SpellSpecifications.search(1L, null, null, null),
                PageRequest.of(0, 2, ORDER));
        Page<Spell> second = spellRepository.findAll(SpellSpecifications.search(1L, null, null, null),
                PageRequest.of(1, 2, ORDER));

        assertThat(first.getContent()).extracting(Spell::getName).containsExactly("Bravo", "alpha");
        assertThat(second.getContent()).extracting(Spell::getName).containsExactly("Charlie");
        assertThat(first.getTotalElements()).isEqualTo(3);
        assertThat(first.getTotalPages()).isEqualTo(2);
    }

    @Test
    void searchPagesSameNamedSpellsDeterministically() {
        // A homebrew spell can share a name with a global one -- uniqueness is
        // only enforced per campaign -- so without an id tiebreaker, level+name
        // sorting can't tell the two Fireballs apart and LIMIT/OFFSET paging
        // can repeat or skip rows across pages.
        Spell globalFireball = spellRepository.save(spell(null, "Fireball", 3, SpellSchool.EVOCATION));
        Spell homebrewFireball = spellRepository.save(spell(1L, "Fireball", 3, SpellSchool.EVOCATION));
        Spell aid = spellRepository.save(spell(null, "Aid", 2, SpellSchool.ABJURATION));

        List<Long> fireballIdsAscending = Stream.of(globalFireball, homebrewFireball)
                .map(Spell::getId)
                .sorted()
                .toList();

        List<Long> ids = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            Page<Spell> result = spellRepository.findAll(SpellSpecifications.search(1L, null, null, null),
                    PageRequest.of(page, 1, ORDER));
            ids.addAll(result.getContent().stream().map(Spell::getId).toList());
        }

        assertThat(ids).containsExactly(aid.getId(), fireballIdsAscending.get(0), fireballIdsAscending.get(1));
    }
}
