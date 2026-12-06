package org.wolvitor.common.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.wolvitor.common.entitites.Session;
import org.wolvitor.common.repos.SessionRepository;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class SessionService {

    private final SessionRepository repo;

    public List<Session> getAllSessions() {
        return repo.findAll();
    }

    public Optional<Session> getSession(Long id) {
        return repo.findById(id);
    }

    public Session createSession(String name) {
        return repo.save(new Session(name));
    }

    public Session save(Session session) {
        return repo.save(session);
    }
}