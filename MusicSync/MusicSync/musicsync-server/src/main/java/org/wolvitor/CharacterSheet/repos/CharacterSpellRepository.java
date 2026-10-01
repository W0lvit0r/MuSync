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

    // The character editor removes a dropped class entry's spell rows before
    // the entry itself (the column is ON DELETE SET NULL on Postgres).
    void deleteByCharacterClass_Id(Long characterClassId);

    // Scoped lookup for the PUT upsert (prepareCharacterSpell): a
    // character may now have more than one row for the same spell -- one
    // per class it was prepared through -- so the plain
    // findByCharacter_IdAndSpell_Id above is no longer enough to find "the"
    // row to update.
    Optional<CharacterSpell> findByCharacter_IdAndSpell_IdAndCharacterClass_Id(
            Long characterId, Long spellId, Long characterClassId);

    // The class-less counterpart of the method above, for PATCH/DELETE
    // addressing the legacy row that predates character_class_id ("classId":
    // null on the wire -- Optional.empty() on CharacterSpellUpdateRequestDTO).
    // Deliberately its own derived method rather than passing a null
    // characterClassId into the nested path above: whether Hibernate renders
    // a null there as "characterClass.id IS NULL" or as an inner join that
    // drops every class-less row depends on how it compiles that path, and
    // getting it wrong would return empty for a row that exists. This method
    // name states the intent explicitly instead of relying on that.
    Optional<CharacterSpell> findByCharacter_IdAndSpell_IdAndCharacterClassIsNull(
            Long characterId, Long spellId);

    // Every row for (character, spell), across however many classes it's
    // been prepared through. Used by PATCH/DELETE when the caller doesn't
    // say classId: 0 rows -> 404, 1 row -> unambiguous, >1 row -> 400 (never
    // pick one silently -- that could unprepare or delete the wrong class's
    // spell). Replaces relying on findByCharacter_IdAndSpell_Id's Optional
    // return, which throws IncorrectResultSizeDataAccessException (a 500)
    // the moment a spell is held through two classes.
    List<CharacterSpell> findAllByCharacter_IdAndSpell_Id(Long characterId, Long spellId);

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
