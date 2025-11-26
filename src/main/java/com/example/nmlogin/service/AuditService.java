package com.example.nmlogin.service;

import com.example.nmlogin.model.AuditLog;
import com.example.nmlogin.repository.AuditLogRepository;
import com.example.nmlogin.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    @Transactional
    public void log(Long userId, String action, String resource, String details, String ipAddress) {
        AuditLog auditLog = new AuditLog();

        if (userId != null) {
            userRepository.findById(userId).ifPresent(auditLog::setUser);
        }

        auditLog.setAction(action);
        auditLog.setResource(resource);
        auditLog.setDetails(details);
        auditLog.setIpAddress(ipAddress);

        auditLogRepository.save(auditLog);
    }

    @Transactional(readOnly = true)
    public List<AuditLog> getRecentLogs(int limit) {
        return auditLogRepository.findTop50ByOrderByCreatedAtDesc();
    }
}