package org.wolvitor.common.controller;

import org.springframework.web.bind.annotation.*;
import org.wolvitor.common.entitites.Session;
import org.wolvitor.common.services.SessionService;

import java.util.List;

@RestController
@RequestMapping("/api/sessions")
public class SessionController {

    private final SessionService service;

    public SessionController(SessionService service) {
        this.service = service;
    }

    @GetMapping
    public List<Session> getAll() {
        return service.getAllSessions();
    }

    @PostMapping
    public Session create(@RequestParam String name) {
        return service.createSession(name);
    }

    @GetMapping("/{id}")
    public Session getById(@PathVariable Long id) {
        return service.getSession(id)
                .orElseThrow(() -> new RuntimeException("Session not found"));
    }
}
