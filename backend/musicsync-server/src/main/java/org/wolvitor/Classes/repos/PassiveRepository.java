package org.wolvitor.Classes.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.Classes.entities.Passive;

@Repository
public interface PassiveRepository extends JpaRepository<Passive, Long> {
}
