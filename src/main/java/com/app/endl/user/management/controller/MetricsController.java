package com.app.endl.user.management.controller;

import com.app.endl.user.management.model.RequestLog;
import com.app.endl.user.management.model.Session;
import com.app.endl.user.management.model.SessionHistory;
import com.app.endl.user.management.repository.RequestLogRepository;
import com.app.endl.user.management.repository.SessionHistoryRepository;
import com.app.endl.user.management.repository.SessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/metrics")
@RequiredArgsConstructor
public class MetricsController {

    private final RequestLogRepository requestLogRepository;
    private final SessionRepository sessionRepository;
    private final SessionHistoryRepository sessionHistoryRepository;

    @GetMapping("/logs")
    @PreAuthorize("hasRole('ADMIN')") 
    public ResponseEntity<List<RequestLog>> getAllRequestLogs() {
        return ResponseEntity.ok(requestLogRepository.findAll());
    }

    @GetMapping("/sessions/active")
    @PreAuthorize("hasRole('ADMIN')") 
    public ResponseEntity<List<Session>> getActiveSessions() {
        return ResponseEntity.ok(sessionRepository.findAll());
    }

    @GetMapping("/sessions/history")
    @PreAuthorize("hasRole('ADMIN')") 
    public ResponseEntity<List<SessionHistory>> getSessionHistory() {
        return ResponseEntity.ok(sessionHistoryRepository.findAll());
    }
}