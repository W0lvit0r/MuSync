package org.wolvitor.CharacterSheet.entities;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.DefenseTypes;
import org.wolvitor.enums.Defendables;

// The concrete stand-in for MUSYNC-97's List<Pair<DefenseType, Defendable>>
// -- neither the JDK nor this codebase has a JPA-mappable Pair type.
// @EqualsAndHashCode (value equality, not reference identity) matters
// here: BattleDefensesImporterTest (Task 8) asserts on a List<DefenseEntry>
// via containsExactly(new DefenseEntry(...), ...), which needs it.
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class DefenseEntry {

    @Enumerated(EnumType.STRING)
    private DefenseTypes defenseType;

    @Enumerated(EnumType.STRING)
    private Defendables defendable;
}
