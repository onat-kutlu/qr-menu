package com.qrmenu.audit.service;

import com.qrmenu.audit.entity.AuditLog;
import com.qrmenu.audit.repository.AuditLogRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Audit service for recording system events.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AuditService {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final Set<String> SENSITIVE_KEYS = Set.of(
            "password", "passwordHash", "oldPassword", "newPassword", "token",
            "accessToken", "refreshToken", "resetToken", "authorization",
            "verificationCode", "secret", "rawRequest", "rawPayload", "credential"
    );

    private final AuditLogRepository auditLogRepository;

    /**
     * Log an audit event.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void log(Long userId, String userEmail, String action, String description) {
        log(userId, userEmail, action, description, null, null, null, null);
    }

    /**
     * Log an audit event with entity information.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void log(Long userId, String userEmail, String action, String description,
                    String entityType, Long entityId, String ipAddress, String userAgent) {
        logTransition(userId, userEmail, action, description, entityType, entityId,
                null, null, null, ipAddress, userAgent);
    }

    /**
     * Log a state transition without retaining raw request bodies or credentials.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logTransition(Long userId, String userEmail, String action, String description,
                              String entityType, Long entityId, Object oldState, Object newState,
                              Map<String, ?> metadata, String ipAddress, String userAgent) {
        AuditLog auditLog = AuditLog.builder()
                .userId(userId)
                .userEmail(userEmail)
                .action(action)
                .description(description)
                .entityType(entityId == null ? null : entityType)
                .entityId(entityId)
                .details(transitionDetails(entityType, entityId, oldState, newState, metadata))
                .ipAddress(ipAddress)
                .userAgent(userAgent)
                .status("SUCCESS")
                .createdAt(LocalDateTime.now())
                .build();

        auditLogRepository.save(auditLog);
        log.info("Audit log: {} - {} - {}", userEmail, action, description);
    }

    /**
     * Log a failed audit event.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logFailure(Long userId, String userEmail, String action, String errorMessage,
                           String entityType, Long entityId, String ipAddress, String userAgent) {
        AuditLog auditLog = AuditLog.builder()
                .userId(userId)
                .userEmail(userEmail)
                .action(action)
                .entityType(entityId == null ? null : entityType)
                .entityId(entityId)
                .details(transitionDetails(entityType, entityId, null, null,
                        Map.of("failureCode", "operation_rejected")))
                .ipAddress(ipAddress)
                .userAgent(userAgent)
                .status("FAILURE")
                .errorMessage(errorMessage)
                .createdAt(LocalDateTime.now())
                .build();

        auditLogRepository.save(auditLog);
        log.warn("Audit log failure: {} - {} - {}", userEmail, action, errorMessage);
    }

    /**
     * Log a login event.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logLogin(Long userId, String email, String ipAddress, String userAgent, boolean success) {
        String action = "LOGIN";
        String status = success ? "SUCCESS" : "FAILURE";
        String errorMessage = success ? null : "Invalid credentials";

        AuditLog auditLog = AuditLog.builder()
                .userId(userId)
                .userEmail(email)
                .action(action)
                .status(status)
                .errorMessage(errorMessage)
                .entityType(userId == null ? null : "User")
                .entityId(userId)
                .details(transitionDetails(userId == null ? null : "User", userId, null, null,
                        Map.of("authentication", status)))
                .ipAddress(ipAddress)
                .userAgent(userAgent)
                .createdAt(LocalDateTime.now())
                .build();

        auditLogRepository.save(auditLog);
        log.info("Audit log: Login {} for {}", status, email);
    }

    /**
     * Log a logout event.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logLogout(Long userId, String email, String ipAddress, String userAgent) {
        AuditLog auditLog = AuditLog.builder()
                .userId(userId)
                .userEmail(email)
                .action("LOGOUT")
                .status("SUCCESS")
                .entityType(userId == null ? null : "User")
                .entityId(userId)
                .details(transitionDetails(userId == null ? null : "User", userId, null, null,
                        Map.of("session", "revoked")))
                .ipAddress(ipAddress)
                .userAgent(userAgent)
                .createdAt(LocalDateTime.now())
                .build();

        auditLogRepository.save(auditLog);
        log.info("Audit log: Logout for {}", email);
    }

    private String transitionDetails(String entityType, Long entityId, Object oldState, Object newState,
                                     Map<String, ?> metadata) {
        Map<String, Object> details = new LinkedHashMap<>();
        if (entityType != null || entityId != null) {
            details.put("subject", Map.of(
                    "type", entityType == null ? "Unknown" : entityType,
                    "id", entityId == null ? "unassigned" : entityId));
        }
        if (oldState != null) {
            details.put("oldState", sanitize(oldState));
        }
        if (newState != null) {
            details.put("newState", sanitize(newState));
        }
        if (metadata != null && !metadata.isEmpty()) {
            details.put("metadata", sanitize(metadata));
        }
        if (details.isEmpty()) {
            return null;
        }
        try {
            return OBJECT_MAPPER.writeValueAsString(details);
        } catch (JsonProcessingException ex) {
            log.warn("Could not serialize audit details for {}: {}", actionName(entityType, entityId), ex.getClass().getSimpleName());
            return null;
        }
    }

    private Object sanitize(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> sanitized = new LinkedHashMap<>();
            map.forEach((key, item) -> {
                String name = String.valueOf(key);
                String normalized = name.replace("_", "").replace("-", "").toLowerCase(Locale.ROOT);
                boolean sensitive = SENSITIVE_KEYS.stream()
                        .map(secret -> secret.replace("_", "").replace("-", "").toLowerCase(Locale.ROOT))
                        .anyMatch(normalized::contains);
                sanitized.put(name, sensitive ? "[REDACTED]" : sanitize(item));
            });
            return sanitized;
        }
        if (value instanceof Iterable<?> iterable) {
            java.util.List<Object> sanitized = new java.util.ArrayList<>();
            iterable.forEach(item -> sanitized.add(sanitize(item)));
            return sanitized;
        }
        if (value == null || value instanceof String || value instanceof Number
                || value instanceof Boolean || value instanceof Enum<?>
                || value instanceof java.time.temporal.TemporalAccessor) {
            return value;
        }
        return "[" + value.getClass().getSimpleName() + "]";
    }

    private String actionName(String entityType, Long entityId) {
        return (entityType == null ? "unknown" : entityType) + ":" + entityId;
    }
}
