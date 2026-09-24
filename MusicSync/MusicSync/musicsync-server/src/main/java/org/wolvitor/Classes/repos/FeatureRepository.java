package org.wolvitor.Classes.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.Classes.entities.Feature;

@Repository
public interface FeatureRepository extends JpaRepository<Feature, Long> {

    // Feats A6: a feat's Spells Selection filters by this class.
    boolean existsBySpellClass_Id(Long classId);
}
