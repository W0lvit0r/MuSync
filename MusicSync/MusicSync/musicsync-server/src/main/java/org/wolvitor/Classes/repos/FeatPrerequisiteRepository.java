package org.wolvitor.Classes.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.wolvitor.Classes.entities.FeatPrerequisite;

import java.util.List;

public interface FeatPrerequisiteRepository extends JpaRepository<FeatPrerequisite, Long> {

    // D20: the FEAT prerequisites that point at a feat.
    List<FeatPrerequisite> findByRequiredFeat_Id(Long featId);
}
