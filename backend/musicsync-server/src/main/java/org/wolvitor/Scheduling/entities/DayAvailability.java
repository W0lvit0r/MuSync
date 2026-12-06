package org.wolvitor.Scheduling.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.wolvitor.enums.AvailabilityColor;

import java.time.LocalDate;

// A player's GREEN/YELLOW/RED pick for one calendar day. One row per
// (campaign, player, date) - a day with no row simply hasn't been picked
// yet, same "no row = unset" convention as ConsentSelection.
@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(
        name = "scheduling_day_availabilities",
        uniqueConstraints = @UniqueConstraint(columnNames = {"campaign_id", "player_user_id", "date"})
)
public class DayAvailability {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "campaign_id")
    private Long campaignId;

    @Column(name = "player_user_id")
    private Long playerUserId;

    private LocalDate date;

    @Enumerated(EnumType.STRING)
    private AvailabilityColor color;
}
