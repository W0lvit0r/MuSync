package org.wolvitor.Classes.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.Classes.entities.Damage;

@Repository
public interface DamageRepository extends JpaRepository<Damage, Long> {
}
