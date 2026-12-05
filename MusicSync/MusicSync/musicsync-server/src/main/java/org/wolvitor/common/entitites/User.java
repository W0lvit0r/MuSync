package org.wolvitor.common.entitites;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.lang.Nullable;

import java.io.Serializable;
import java.time.Instant;
import java.util.List;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "users")
public class User implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    //TODO: Make it settable over frontend
    private String email;

    // BCrypt hash of the current password reset code (never the code itself).
    private String resetCode;

    private String loginCode;

    private boolean accepted;

    @Nullable
    @ManyToMany
    private List<Campaign> campaigns;

    // When the current reset code stops working. Null when no reset is pending.
    @Nullable
    private Instant resetCodeExpiresAt;
}

