package org.wolvitor.Inventory.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.Inventory.entities.BaseArmor;
import org.wolvitor.enums.ArmorType;

import java.util.List;
import java.util.Optional;

@Repository
public interface BaseArmorRepository extends JpaRepository<BaseArmor, Long> {
    Optional<BaseArmor> findByArmorType(ArmorType armorType);

    List<BaseArmor> findAllByOrderByIdAsc();
}
