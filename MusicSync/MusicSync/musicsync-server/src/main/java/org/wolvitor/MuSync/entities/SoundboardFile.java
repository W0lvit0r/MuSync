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
@DiscriminatorValue("REMOTE")
public class SoundboardFile extends SoundboardTrack {

    private String artist;
    private Long size;
    private String checksum;
    private Long lastModified;

}