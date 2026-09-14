package org.wolvitor.Modifications.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.CharacterSheet.entities.Character;
import org.wolvitor.enums.AdjustableValue;

// One row per Modification on one of a Character's directly-scalar values
// (an Ability Score, Armor Class, or Initiative) -- those three keep their
// existing Base-Value fields and import logic untouched (MUSYNC-137); this
// is purely the added Modification list.
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "character_value_modifications")
public class CharacterValueModification extends Modification {

    @ManyToOne
    @JoinColumn(name = "character_id")
    private Character character;

    @Enumerated(EnumType.STRING)
    private AdjustableValue slot;
}
