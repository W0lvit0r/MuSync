package org.wolvitor.Inventory.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.Inventory.entities.BaseWeapon;
import org.wolvitor.enums.WeaponType;

import java.util.List;
import java.util.Optional;

@Repository
public interface BaseWeaponRepository extends JpaRepository<BaseWeapon, Long> {
    Optional<BaseWeapon> findByWeaponType(WeaponType weaponType);

    List<BaseWeapon> findAllByOrderByIdAsc();
}
