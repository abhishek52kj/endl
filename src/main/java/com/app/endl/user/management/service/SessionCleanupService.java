package com.app.endl.user.management.service;

import com.app.endl.user.management.model.Session;
import com.app.endl.user.management.model.SessionHistory;
import com.app.endl.user.management.repository.SessionHistoryRepository;
import com.app.endl.user.management.repository.SessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class SessionCleanupService {

    private final SessionRepository sessionRepository;
    private final SessionHistoryRepository sessionHistoryRepository;

    @Value("${app.session.timeout-minutes:30}")
    private long sessionTimeoutMinutes;

    @Value("${app.session.cleanup-batch-size:500}")
    private int batchSize;

    /**
     * Runs periodically and archives timed-out sessions:
     * coalesce(lastActive, issuedAt) < now - timeout
     */
    @Scheduled(fixedDelayString = "${app.session.cleanup-rate-ms:60000}")
    @Transactional
    public void cleanupInactiveSessions() {
        final Instant cutoff = Instant.now().minus(sessionTimeoutMinutes, ChronoUnit.MINUTES);

        int totalArchived = 0;
        while (true) {
            List<Session> expired = sessionRepository.findExpiredBefore(cutoff, PageRequest.of(0, batchSize));
            if (expired.isEmpty()) break;

            List<SessionHistory> historyBatch = new ArrayList<>(expired.size());
            Instant now = Instant.now();

            for (Session s : expired) {
                SessionHistory h = new SessionHistory();
                h.setUser(s.getUser());
                h.setToken(s.getToken());
                h.setCreatedAt(s.getCreatedAt());
                h.setIssuedAt(s.getIssuedAt());
                h.setLastActive(s.getLastActive());
                h.setActive(false);
                h.setInvalidationReason("TIMEOUT");
                h.setInvalidatedAt(now);
                historyBatch.add(h);
            }

            sessionHistoryRepository.saveAll(historyBatch);
            sessionRepository.deleteAllInBatch(expired);
            totalArchived += expired.size();
        }

        if (totalArchived == 0) {
            log.debug("Session cleanup: no expired sessions (timeout={} min).", sessionTimeoutMinutes);
        } else {
            log.info("Session cleanup: archived {} sessions (timeout={} min).", totalArchived, sessionTimeoutMinutes);
        }
    }
}
