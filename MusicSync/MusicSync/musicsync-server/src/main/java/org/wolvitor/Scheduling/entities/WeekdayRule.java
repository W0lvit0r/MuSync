package org.wolvitor.Scheduling.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.DayOfWeek;
import java.time.LocalTime;

// A player's recurring rule for one weekday: earliest start / latest end,
// or "allDay" (non-restraining - startTime/endTime are ignored and stored
// null when allDay is set). One row per (campaign, player, weekday); a
// weekday with no row hasn't been configured yet and is treated the same
// as allDay by the calculation logic (see AvailabilityCalculator).
@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(
        name = "scheduling_weekday_rules",
        uniqueConstraints = @UniqueConstraint(columnNames = {"campaign_id", "player_user_id", "day_of_week"})
)
public class WeekdayRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "campaign_id")
    private Long campaignId;

    @Column(name = "player_user_id")
    private Long playerUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "day_of_week")
    private DayOfWeek dayOfWeek;

    private LocalTime startTime;

    private LocalTime endTime;

    private boolean allDay;
}
