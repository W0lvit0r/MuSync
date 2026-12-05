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

    // Used by the auth interceptor on every campaign-scoped request, so it is a
    // single query instead of loading the campaign with its member list.
    @Query("SELECT COUNT(c) > 0 FROM Campaign c LEFT JOIN c.users u " +
            "WHERE c.id = :campaignId AND (u.id = :userId OR c.owner.id = :userId)")
    boolean isMember(@Param("campaignId") Long campaignId, @Param("userId") Long userId);

    @Query("SELECT COUNT(c) > 0 FROM Campaign c " +
            "WHERE c.id = :campaignId AND c.owner.id = :userId")
    boolean isOwner(@Param("campaignId") Long campaignId, @Param("userId") Long userId);
}
