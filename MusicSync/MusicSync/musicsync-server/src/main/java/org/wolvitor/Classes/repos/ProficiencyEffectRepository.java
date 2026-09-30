package org.wolvitor.Classes.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.Classes.entities.ProficiencyEffect;

@Repository
public interface ProficiencyEffectRepository extends JpaRepository<ProficiencyEffect, Long> {}
