package org.wolvitor.common.entitites;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "sessions")
@Getter
@Setter
public class Session {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String sessionName;
    private String currentTrack;
    private Instant startTime;
    private boolean playing;

    // Constructors
    public Session() {}

    public Session(String sessionName) {
        this.sessionName = sessionName;
        this.playing = false;
    }
}
