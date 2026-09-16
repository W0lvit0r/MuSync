package org.wolvitor.Classes.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.Classes.entities.SpellEffect;

@Repository
public interface SpellEffectRepository extends JpaRepository<SpellEffect, Long> {
    boolean existsBySpell_Id(Long spellId);
}
