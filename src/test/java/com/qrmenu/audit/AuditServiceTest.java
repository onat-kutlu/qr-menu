package com.qrmenu.audit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qrmenu.audit.entity.AuditLog;
import com.qrmenu.audit.repository.AuditLogRepository;
import com.qrmenu.audit.service.AuditService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock
    private AuditLogRepository repository;

    @Test
    void shouldPersistActorSubjectAndOldNewStateWithoutSecrets() throws Exception {
        AuditService service = new AuditService(repository);

        service.logTransition(8L, "admin@example.com", "UPDATE_USER", "Updated user",
                "User", 11L,
                Map.of("active", true, "passwordHash", "old-hash"),
                Map.of("active", false, "token", "secret-token"),
                Map.of("companyId", 4L, "authorization", "Bearer secret"), null, "JUnit");

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(repository).save(captor.capture());
        AuditLog log = captor.getValue();
        JsonNode details = new ObjectMapper().readTree(log.getDetails());

        assertEquals(8L, log.getUserId());
        assertEquals(11L, log.getEntityId());
        assertEquals("User", details.at("/subject/type").asText());
        assertEquals("[REDACTED]", details.at("/oldState/passwordHash").asText());
        assertEquals("[REDACTED]", details.at("/newState/token").asText());
        assertEquals("[REDACTED]", details.at("/metadata/authorization").asText());
        assertFalse(log.getDetails().contains("secret-token"));
    }

    @Test
    void shouldLeaveEntityPairNullForUnknownLoginActor() {
        AuditService service = new AuditService(repository);

        service.logLogin(null, "unknown@example.com", "127.0.0.1", "JUnit", false);

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(repository).save(captor.capture());
        assertNull(captor.getValue().getEntityId());
        assertNull(captor.getValue().getEntityType());
        assertNotNull(captor.getValue().getDetails());
    }
}
