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
@Table(name = "soundboard_slots")
public class SoundboardSlot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long relativeId;

    private String label;

    @ManyToOne
    @JoinColumn(name = "soundboard_group_id")
    private SoundboardGroup group;

    @ManyToOne
    @JoinColumn(name = "file_id")
    private SoundboardTrack sound;

    private String color;

    public SoundboardSlot(Long relativeId, SoundboardGroup group, String label, SoundboardTrack sound, String color) {
        this.relativeId = relativeId;
        this.label = label;
        this.group = group;
        this.sound = sound;
        this.color = color;
    }

    public SoundboardSlot(Long relativeId, String label, SoundboardTrack sound, String color) {
        this.relativeId = relativeId;
        this.label = label;
        this.sound = sound;
        this.color = color;
    }

}
