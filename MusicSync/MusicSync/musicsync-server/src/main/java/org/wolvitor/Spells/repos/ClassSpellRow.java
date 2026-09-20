package org.wolvitor.Spells.repos;

// One (class, spell) pair reached through a spell list: which class the
// list is for, and one spell on it.
//
// A top-level record rather than a nested one purely so the JPQL
// constructor expressions in SpellListRepository can name it without a
// binary `$` in the query string.
//
// Ids, not entities: the spells are then loaded in one further entity
// query, which is what lets Spell.damages and Spell.upcastRows come back
// on their @Fetch(FetchMode.SUBSELECT) instead of one query per spell.
public record ClassSpellRow(Long classId, Long spellId) {
}
