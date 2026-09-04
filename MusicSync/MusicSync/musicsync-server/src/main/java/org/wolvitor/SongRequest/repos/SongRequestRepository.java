package org.wolvitor.SongRequest.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.SongRequest.entities.SongRequest;

import java.util.List;
import java.util.Optional;

@Repository
public interface SongRequestRepository extends JpaRepository<SongRequest, Long> {
    List<SongRequest> findByCampaignIdOrderByRequestedAtAsc(Long campaignId);
    Optional<SongRequest> findByIdAndCampaignId(Long id, Long campaignId);
}
