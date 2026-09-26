package org.wolvitor.common.entitites;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// V34 (E0 spell-seed infra, umbrella spec D12): which version of each
// committed seed file has been applied, so startup seeders skip
// re-applying and rows don't churn. Shared by every later content seeder.
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "seed_state")
public class SeedState {

    @Id
    @Column(name = "seed_name")
    private String seedName;

    @Column(name = "version", nullable = false)
    private int version;
}
