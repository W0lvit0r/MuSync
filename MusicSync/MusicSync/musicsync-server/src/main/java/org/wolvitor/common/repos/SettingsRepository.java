package org.wolvitor.common.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.wolvitor.common.entitites.SettingsEntity;

public interface SettingsRepository extends JpaRepository<SettingsEntity, Long> {

}