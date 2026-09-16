package org.wolvitor.CharacterSheet.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSpell;
import org.wolvitor.Spells.entities.Spell;
import org.wolvitor.Spells.repos.SpellRepository;
import org.wolvitor.enums.AreaOfEffectShape;
import org.wolvitor.enums.CastingTime;
import org.wolvitor.enums.DurationUnit;
import org.wolvitor.enums.RangeType;
import org.wolvitor.enums.SpellSchool;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
class CharacterSpellRepositoryTest {

    @Autowired
    private CharacterSpellRepository characterSpellRepository;
    @Autowired
    private CharacterRepository characterRepository;
    @Autowired
    private SpellRepository spellRepository;

    private Character character(Long campaignId, Long ownerId) {
        Character character = new Character();
        character.setCampaignId(campaignId);
        character.setOwnerId(ownerId);
        return character;
    }

    private Spell spell(String name) {
        return new Spell(null, null, name, 0, SpellSchool.EVOCATION, CastingTime.ACTION, 1,
                RangeType.RANGED, 30, AreaOfEffectShape.NONE, null, null, true, false, false,
                null, false, false, 0, DurationUnit.INSTANTANEOUS, "A minor spark.", "");
    }

    @Test
    void savesAndFindsByCharacterAndSpell() {
        Character owner = characterRepository.save(character(1L, 99L));
        Spell fireBolt = spellRepository.save(spell("Fire Bolt"));

        characterSpellRepository.save(new CharacterSpell(null, owner, fireBolt, true, true));

        Optional<CharacterSpell> found = characterSpellRepository
                .findByCharacter_IdAndSpell_Id(owner.getId(), fireBolt.getId());
        assertThat(found).isPresent();
        assertThat(found.get().isKnown()).isTrue();
        assertThat(found.get().isPrepared()).isTrue();

        List<CharacterSpell> all = characterSpellRepository.findByCharacter_Id(owner.getId());
        assertThat(all).hasSize(1);
    }

    @Test
    void rejectsDuplicateCharacterSpellPair() {
        Character owner = characterRepository.save(character(1L, 99L));
        Spell fireBolt = spellRepository.save(spell("Fire Bolt"));
        characterSpellRepository.saveAndFlush(new CharacterSpell(null, owner, fireBolt, true, true));

        CharacterSpell duplicate = new CharacterSpell(null, owner, fireBolt, false, true);

        assertThatThrownBy(() -> characterSpellRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
