package com.app.endl.user.management.service;

import com.app.endl.user.management.model.Session;
import com.app.endl.user.management.model.SessionHistory;
import com.app.endl.user.management.repository.SessionHistoryRepository;
import com.app.endl.user.management.repository.SessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class SessionService {

    private final SessionRepository sessionRepository;
    private final SessionHistoryRepository sessionHistoryRepository;

    @Value("${app.session.touch-throttle-seconds:60}")
    private long touchThrottleSeconds;

    @Transactional
    public void touch(String token, Instant now) {
        sessionRepository.findByToken(token).ifPresent(session -> {
            Instant pivot = session.getLastActive() != null ? session.getLastActive() : session.getIssuedAt();
            
            if (ChronoUnit.SECONDS.between(pivot, now) >= touchThrottleSeconds) {
                session.setLastActive(now);
                sessionRepository.save(session);
            }
        });
    }

    @Transactional
    public void invalidate(String token, String reason) {
        sessionRepository.findByToken(token).ifPresent(session -> {
            moveSessionToHistory(session, reason);
            sessionRepository.delete(session);
        });
    }

    @Transactional
    public int invalidateAllForUser(Long userId, String reason) {
        List<Session> sessions = sessionRepository.findByUserId(userId);
        
        if (sessions.isEmpty()) return 0;

        sessions.forEach(session -> moveSessionToHistory(session, reason));
        
        sessionRepository.deleteAllInBatch(sessions);
        return sessions.size();
    }
    
    private void moveSessionToHistory(Session session, String reason) {
        SessionHistory history = new SessionHistory();
        history.setUser(session.getUser());
        history.setToken(session.getToken());
        
        history.setCreatedAt(session.getCreatedAt());
        history.setIssuedAt(session.getIssuedAt()); 
        history.setLastActive(session.getLastActive());
        
        history.setActive(false);
        history.setInvalidationReason(reason);
        history.setInvalidatedAt(Instant.now());
        
        sessionHistoryRepository.save(history);
    }
}