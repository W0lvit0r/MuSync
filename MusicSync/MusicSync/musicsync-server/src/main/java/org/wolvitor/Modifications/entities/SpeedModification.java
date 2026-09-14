package org.wolvitor.Modifications.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.CharacterSheet.entities.SpeedEntry;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "speed_modifications")
public class SpeedModification extends Modification {

    @ManyToOne
    @JoinColumn(name = "speed_entry_id")
    private SpeedEntry speedEntry;
}
