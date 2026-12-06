package org.wolvitor.Modifications.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.CharacterSheet.entities.SenseEntry;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "sense_modifications")
public class SenseModification extends Modification {

    @ManyToOne
    @JoinColumn(name = "sense_entry_id")
    private SenseEntry senseEntry;
}
