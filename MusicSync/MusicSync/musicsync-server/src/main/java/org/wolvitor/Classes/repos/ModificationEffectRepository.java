package org.wolvitor.Classes.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.Classes.entities.ModificationEffect;

@Repository
public interface ModificationEffectRepository extends JpaRepository<ModificationEffect, Long> {
}
