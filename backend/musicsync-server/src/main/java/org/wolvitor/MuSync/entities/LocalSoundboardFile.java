package org.wolvitor.MuSync.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.common.entitites.Campaign;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@DiscriminatorValue("LOCAL")
public class LocalSoundboardFile extends SoundboardTrack {
    @ManyToOne
    @JoinColumn(name = "campaign_id")
    private Campaign campaign;
}