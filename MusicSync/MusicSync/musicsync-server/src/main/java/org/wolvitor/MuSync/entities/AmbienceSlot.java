package org.wolvitor.MuSync.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "ambience_slot")
public class AmbienceSlot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long relativeId;

    private String label;

    @ManyToOne
    @JoinColumn(name = "ambience_group_id")
    private AmbienceGroup group;

    @ManyToOne
    @JoinColumn(name = "file_id")
    private AmbienceTrack sound;

    private String color;

    public AmbienceSlot(Long relativeId, AmbienceGroup group, String label, AmbienceTrack sound, String color) {
        this.relativeId = relativeId;
        this.label = label;
        this.group = group;
        this.sound = sound;
        this.color = color;
    }

    public AmbienceSlot(Long relativeId, String label, AmbienceTrack sound, String color) {
        this.relativeId = relativeId;
        this.label = label;
        this.sound = sound;
        this.color = color;
    }

}
