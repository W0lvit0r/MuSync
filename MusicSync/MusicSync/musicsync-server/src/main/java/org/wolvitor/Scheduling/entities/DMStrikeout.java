package org.wolvitor.Scheduling.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

// A date the DM has struck out for the whole campaign - independent of any
// player's own data. One row per (campaign, date); presence of a row means
// struck out, absence means not struck out.
@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(
        name = "scheduling_dm_strikeouts",
        uniqueConstraints = @UniqueConstraint(columnNames = {"campaign_id", "date"})
)
public class DMStrikeout {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "campaign_id")
    private Long campaignId;

    private LocalDate date;
}
