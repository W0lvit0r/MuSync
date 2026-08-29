package org.wolvitor.common.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.common.entitites.CatalogItem;

@Repository
public interface CatalogItemRepository extends JpaRepository<CatalogItem, Long> {
}
