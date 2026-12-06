package org.wolvitor.Classes.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.Classes.entities.ConditionEffect;

@Repository
public interface ConditionEffectRepository extends JpaRepository<ConditionEffect, Long> {
}
