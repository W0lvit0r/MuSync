package org.wolvitor.common.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.wolvitor.common.entitites.Campaign;

import java.util.List;
import java.util.Optional;

public interface CampaignRepository extends JpaRepository<Campaign, Long> {

    @Query("SELECT c FROM Campaign c " +
            "WHERE :userId IN (SELECT u.id FROM c.users u) ")
    List<Campaign> findAllByUserId(@Param("userId") Long userId);

    @Query("SELECT c FROM Campaign c " +
            "WHERE :passcode = c.passcode")
    Optional<Campaign> findByPasscode(@Param("passcode") String passcode);

}