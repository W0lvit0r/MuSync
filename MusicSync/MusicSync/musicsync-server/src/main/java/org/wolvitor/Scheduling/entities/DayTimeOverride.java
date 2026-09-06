package org.wolvitor.Scheduling.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;

// A player's one-off start/end override for a specific date, superseding
// that date's WeekdayRule. One row per (campaign, player, date); a date
// with no row falls back to the WeekdayRule for that date's weekday.
@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(
        name = "scheduling_day_time_overrides",
        uniqueConstraints = @UniqueConstraint(columnNames = {"campaign_id", "player_user_id", "date"})
)
public class DayTimeOverride {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "campaign_id")
    private Long campaignId;

    @Column(name = "player_user_id")
    private Long playerUserId;

    private LocalDate date;

    private LocalTime startTime;

    private LocalTime endTime;
}
