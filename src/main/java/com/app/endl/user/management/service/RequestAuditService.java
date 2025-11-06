package com.app.endl.user.management.service;

import com.app.endl.user.management.model.RequestLog;
import com.app.endl.user.management.repository.RequestLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RequestAuditService {

    private final RequestLogRepository requestLogRepository;

    @Transactional(propagation = Propagation.SUPPORTS)
    public void save(RequestLog log) {
        requestLogRepository.save(log);
    }
}