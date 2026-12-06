package org.wolvitor.Spells.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.wolvitor.Spells.entities.SpellUpcastRow;

public interface SpellUpcastRowRepository extends JpaRepository<SpellUpcastRow, Long> {
}
