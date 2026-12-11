package com.sentinelGuard.threat_monitoring_service.service;

import com.sentinelGuard.threat_monitoring_service.entity.securityEventEntity;
import com.sentinelGuard.threat_monitoring_service.repo.securityEventRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class securityEventStreamService {
    private final securityEventRepo repo;

    @Transactional(readOnly = true)
    public List<securityEventEntity> latest() {
        return repo.findTop50ByOrderByIdDesc();
    }

    @Transactional(readOnly = true)
    public List<securityEventEntity> after(Long lastId) {
        return repo.findTop50ByIdGreaterThanOrderByIdAsc(lastId);
    }
}
