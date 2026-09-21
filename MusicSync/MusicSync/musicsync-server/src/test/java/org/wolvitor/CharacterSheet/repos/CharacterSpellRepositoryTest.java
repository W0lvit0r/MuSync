package org.wolvitor.CharacterSheet.repos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.CharacterSheet.entities.CharacterSpell;
import org.wolvitor.CharacterSheet.entities.Class;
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
    @Autowired
    private CharacterClassEntryRepository characterClassEntryRepository;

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
    void rejectsDuplicateCharacterSpellClassTriple() {
        Character owner = characterRepository.save(character(1L, 99L));
        Spell fireBolt = spellRepository.save(spell("Fire Bolt"));
        Class wizard = new Class();
        wizard.setCharacter(owner);
        wizard.setName("Wizard");
        wizard = characterClassEntryRepository.save(wizard);

        CharacterSpell first = new CharacterSpell(null, owner, fireBolt, true, true);
        first.setCharacterClass(wizard);
        characterSpellRepository.saveAndFlush(first);

        CharacterSpell duplicate = new CharacterSpell(null, owner, fireBolt, false, true);
        duplicate.setCharacterClass(wizard);

        assertThatThrownBy(() -> characterSpellRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void permitsTwoRowsForTheSameCharacterAndSpellThroughDifferentClasses() {
        Character owner = characterRepository.save(character(1L, 99L));
        Spell fireBolt = spellRepository.save(spell("Fire Bolt"));
        Class wizard = new Class();
        wizard.setCharacter(owner);
        wizard.setName("Wizard");
        wizard = characterClassEntryRepository.save(wizard);
        Class cleric = new Class();
        cleric.setCharacter(owner);
        cleric.setName("Cleric");
        cleric = characterClassEntryRepository.save(cleric);

        CharacterSpell viaWizard = new CharacterSpell(null, owner, fireBolt, true, true);
        viaWizard.setCharacterClass(wizard);
        characterSpellRepository.saveAndFlush(viaWizard);

        CharacterSpell viaCleric = new CharacterSpell(null, owner, fireBolt, true, true);
        viaCleric.setCharacterClass(cleric);
        characterSpellRepository.saveAndFlush(viaCleric);

        assertThat(characterSpellRepository.findByCharacter_Id(owner.getId())).hasSize(2);
    }

    // Documents the NULL trap called out in V25's migration comment: NULLs
    // are distinct in a unique index, so two rows sharing (character, spell)
    // that BOTH have no class link are not caught by this constraint. Not a
    // bug in this test -- a decided, documented gap (see V25's comment),
    // exercised here so a future change to that decision has a test to
    // update rather than a silent behaviour change.
    @Test
    void permitsDuplicateCharacterSpellPairWhenBothRowsHaveNoClassLink() {
        Character owner = characterRepository.save(character(1L, 99L));
        Spell fireBolt = spellRepository.save(spell("Fire Bolt"));
        characterSpellRepository.saveAndFlush(new CharacterSpell(null, owner, fireBolt, true, true));

        CharacterSpell duplicate = new CharacterSpell(null, owner, fireBolt, false, true);

        characterSpellRepository.saveAndFlush(duplicate);

        assertThat(characterSpellRepository.findByCharacter_Id(owner.getId())).hasSize(2);
    }

    // task-4-brief.md: PATCH/DELETE must be able to address the class-less
    // row (predates character_class_id) even when the same spell also has a
    // classed row -- this is what CharacterSpellUpdateRequestDTO's
    // Optional<Long> classId, when explicitly null, resolves to. Proven
    // against a persisted class-less row sitting alongside a classed one for
    // the same spell, not just in isolation.
    @Test
    void findsTheClasslessRowByExplicitClassIsNullEvenWhenAClassedRowExistsForTheSameSpell() {
        Character owner = characterRepository.save(character(1L, 99L));
        Spell fireBolt = spellRepository.save(spell("Fire Bolt"));
        Class wizard = new Class();
        wizard.setCharacter(owner);
        wizard.setName("Wizard");
        wizard = characterClassEntryRepository.save(wizard);

        CharacterSpell classless = new CharacterSpell(null, owner, fireBolt, true, true);
        characterSpellRepository.saveAndFlush(classless);
        CharacterSpell viaWizard = new CharacterSpell(null, owner, fireBolt, false, true);
        viaWizard.setCharacterClass(wizard);
        characterSpellRepository.saveAndFlush(viaWizard);

        Optional<CharacterSpell> found = characterSpellRepository
                .findByCharacter_IdAndSpell_IdAndCharacterClassIsNull(owner.getId(), fireBolt.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(classless.getId());
        assertThat(found.get().getCharacterClass()).isNull();
    }

    @Test
    void findAllByCharacterAndSpellReturnsEveryRowAcrossClasses() {
        Character owner = characterRepository.save(character(1L, 99L));
        Spell fireBolt = spellRepository.save(spell("Fire Bolt"));
        Class wizard = new Class();
        wizard.setCharacter(owner);
        wizard.setName("Wizard");
        wizard = characterClassEntryRepository.save(wizard);

        CharacterSpell classless = new CharacterSpell(null, owner, fireBolt, true, true);
        characterSpellRepository.saveAndFlush(classless);
        CharacterSpell viaWizard = new CharacterSpell(null, owner, fireBolt, false, true);
        viaWizard.setCharacterClass(wizard);
        characterSpellRepository.saveAndFlush(viaWizard);

        assertThat(characterSpellRepository.findAllByCharacter_IdAndSpell_Id(owner.getId(), fireBolt.getId()))
                .hasSize(2);
    }

    // task-4-brief.md's "check and report, do not fix" question: does
    // passing a null classId into the EXISTING nested-path method
    // (findByCharacter_IdAndSpell_IdAndCharacterClass_Id, used unchanged by
    // the PUT/prepare route) find the class-less row, or does Hibernate
    // compile "characterClass.id = :classId" as an inner join that drops
    // every class-less row before the null comparison ever runs?
    //
    // Answered here against a persisted class-less row: it DOES find the
    // row. The generated SQL (visible with spring.jpa.show-sql, captured
    // running this test) is
    //   ... left join character_classes cc1_0 on cc1_0.id = cs1_0.character_class_id
    //   ... where ... and cc1_0.id is null
    // -- a LEFT join with "is null" on the joined table's id, which is
    // exactly "characterClass IS NULL" semantics, not an inner join that
    // would silently drop the row. On this Hibernate/Spring Data JPA
    // version, a null parameter on a single-valued-association path in a
    // derived query method compiles to a left join, not an inner one.
    //
    // So the PUT route's null-classId double-insert the brief asked about is
    // NOT real, for two independent reasons: this method itself handles null
    // correctly (proven here), AND prepareCharacterSpell's own classId
    // membership guard already 400s on a null classId before this method is
    // ever called (proven in CharacterSpellPrepareTest.
    // nullClassIdIsRejectedByTheMembershipGuardBeforeTheRepositoryIsEverCalled).
    @Test
    void nestedPathMethodFindsTheClasslessRowEvenWithANullClassIdParameter() {
        Character owner = characterRepository.save(character(1L, 99L));
        Spell fireBolt = spellRepository.save(spell("Fire Bolt"));
        CharacterSpell classless = characterSpellRepository
                .saveAndFlush(new CharacterSpell(null, owner, fireBolt, true, true));

        Optional<CharacterSpell> found = characterSpellRepository
                .findByCharacter_IdAndSpell_IdAndCharacterClass_Id(owner.getId(), fireBolt.getId(), null);

        assertThat(found).contains(classless);
    }
}
