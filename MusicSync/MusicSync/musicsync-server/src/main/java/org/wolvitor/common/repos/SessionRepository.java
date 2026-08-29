package org.wolvitor.common.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.wolvitor.common.entitites.Session;

public interface SessionRepository extends JpaRepository<Session, Long> {
}
