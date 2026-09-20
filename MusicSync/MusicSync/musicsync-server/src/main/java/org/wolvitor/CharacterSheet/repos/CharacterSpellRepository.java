package org.wolvitor.CharacterSheet.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.wolvitor.CharacterSheet.entities.CharacterSpell;

import java.util.List;
import java.util.Optional;

public interface CharacterSpellRepository extends JpaRepository<CharacterSpell, Long> {
    List<CharacterSpell> findByCharacter_Id(Long characterId);
    Optional<CharacterSpell> findByCharacter_IdAndSpell_Id(Long characterId, Long spellId);
    boolean existsByCharacter_IdAndSpell_Id(Long characterId, Long spellId);
    boolean existsBySpell_Id(Long spellId);

    // Scoped lookup for the PUT upsert (prepareCharacterSpell): a
    // character may now have more than one row for the same spell -- one
    // per class it was prepared through -- so the plain
    // findByCharacter_IdAndSpell_Id above is no longer enough to find "the"
    // row to update.
    Optional<CharacterSpell> findByCharacter_IdAndSpell_IdAndCharacterClass_Id(
            Long characterId, Long spellId, Long characterClassId);

    // The spellbook read (SpellbookAssembler): EVERY one of a character's
    // rows -- prepared or not -- with their spell and their class entry
    // already attached, so mapping them costs no further query. Spell.
    // damages and Spell.upcastRows then come back on their
    // @Fetch(FetchMode.SUBSELECT), one query for all of these spells rather
    // than one per spell.
    //
    // Was `findPreparedWithSpells`, filtered to prepared = true here. That
    // hid the unprepared rows the available side's unlisted bucket needs: a
    // spell that reached the sheet off-list and was later unprepared (PATCH
    // sets prepared=false but never deletes the row) has to stay reachable,
    // not disappear because this query only ever returned prepared rows.
    // Filtering by `prepared` is now the caller's job -- SpellbookAssembler
    // does it in memory once, rather than the database doing it here and
    // hiding half the rows from every caller for good.
    @Query("""
            select row from CharacterSpell row
              join fetch row.spell
              left join fetch row.characterClass
            where row.character.id = :characterId
            order by row.id asc
            """)
    List<CharacterSpell> findByCharacterIdWithSpells(@Param("characterId") Long characterId);
}
