package org.wolvitor.Classes.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.wolvitor.Classes.entities.Subclass;

import java.util.List;

public interface SubclassRepository extends JpaRepository<Subclass, Long> {
    List<Subclass> findByCampaignIdIsNull();

    List<Subclass> findByCampaignId(Long campaignId);

    List<Subclass> findByParentClass_Id(Long classId);

    boolean existsByParentClass_Id(Long classId);
}
