package org.wolvitor.PotionCraft.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(
        name = "team_up_participants",
        uniqueConstraints = @UniqueConstraint(columnNames = {"team_up_session_id", "user_id"})
)
public class TeamUpParticipant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long teamUpSessionId;

    // Denormalized from the session for a cheap "is this user already in an
    // active Team-Up in this campaign?" lookup without a join.
    private Long campaignId;

    private Long userId;

    // null until this participant's first roll ("-" in the UI).
    private Integer lastRoll;
}
