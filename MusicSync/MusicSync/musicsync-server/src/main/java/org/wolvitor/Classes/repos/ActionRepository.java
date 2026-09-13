package org.wolvitor.Classes.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.wolvitor.Classes.entities.Action;

@Repository
public interface ActionRepository extends JpaRepository<Action, Long> {
    boolean existsByParentAction_Id(Long parentActionId);
}
