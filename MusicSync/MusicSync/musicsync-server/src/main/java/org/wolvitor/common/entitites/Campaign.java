package org.wolvitor.common.entitites;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.util.List;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "campaigns")
public class Campaign implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    private String passcode;

    @ManyToMany
    @JoinTable(
            name = "campaign_users",
            joinColumns = @JoinColumn(name = "campaign_id"),
            inverseJoinColumns = @JoinColumn(name = "user_id")
    )
    private List<User> users;

    @ManyToOne
    @JoinColumn(name = "owner_id")
    private User owner;

    @ManyToMany
    @JoinTable(
            name = "campaign_coowners",
            joinColumns = @JoinColumn(name = "campaign_id"),
            inverseJoinColumns = @JoinColumn(name = "user_id")
    )
    private List<User> coOwners;

    @OneToOne(
            cascade = CascadeType.ALL,
            orphanRemoval = true,
            fetch = FetchType.LAZY
    )
    @JoinColumn(name = "settings_id")
    private SettingsEntity settings;

    public Campaign(String name, String passcode, List<User> users, User owner, List<User> coOwners, SettingsEntity settingsEntity) {
        this.name = name;
        this.passcode = passcode;
        this.users = users;
        this.owner = owner;
        this.coOwners = coOwners;
        this.settings = settingsEntity;
    }
}
