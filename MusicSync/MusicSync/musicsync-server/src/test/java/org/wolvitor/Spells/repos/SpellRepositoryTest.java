package org.wolvitor.Spells.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellSchool;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class SpellRepositoryTest {

    @Autowired
    private SpellRepository spellRepository;

    private Spell globalSpell(String name) {
        return new Spell(null, null, name, 3, SpellSchool.EVOCATION, CastingTime.ACTION, 1,
                RangeType.RANGED, 150, AreaOfEffectShape.SPHERE, 20, null,
                true, true, true, "A tiny ball of bat guano and sulfur.",
                false, false, 0, DurationUnit.INSTANTANEOUS,
                "A bright streak flashes from your pointing finger...", "");
    }

    private Spell homebrewSpell(Long campaignId, String name) {
        return new Spell(null, campaignId, name, 1, SpellSchool.EVOCATION, CastingTime.ACTION, 1,
                RangeType.TOUCH, null, AreaOfEffectShape.NONE, null, null,
                true, false, false, null,
                false, false, 0, DurationUnit.INSTANTANEOUS,
                "A homebrew cantrip.", "");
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
    void findByCampaignIdIsNullOrCampaignIdReturnsGlobalAndCampaignSpells() {
        spellRepository.save(globalSpell("Fireball"));
        spellRepository.save(homebrewSpell(1L, "Homebrew Blast"));
        spellRepository.save(homebrewSpell(2L, "Other Campaign Spell"));

        List<Spell> result = spellRepository.findByCampaignIdIsNullOrCampaignId(1L);

        assertThat(result).extracting(Spell::getName)
                .containsExactlyInAnyOrder("Fireball", "Homebrew Blast");
    }
}
