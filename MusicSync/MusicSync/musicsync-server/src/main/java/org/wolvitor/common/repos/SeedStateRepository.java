package org.wolvitor.common.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.wolvitor.common.entitites.SeedState;

public interface SeedStateRepository extends JpaRepository<SeedState, String> {

}
