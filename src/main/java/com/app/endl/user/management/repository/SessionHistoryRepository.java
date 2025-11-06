package com.app.endl.user.management.repository;

import com.app.endl.user.management.model.SessionHistory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SessionHistoryRepository extends JpaRepository<SessionHistory, Long> {
}
