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
import org.wolvitor.enums.Ability;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "saving_throw_modifications")
public class SavingThrowModification extends Modification {

    @ManyToOne
    @JoinColumn(name = "character_id")
    private Character character;

    @Enumerated(EnumType.STRING)
    private Ability ability;
}
