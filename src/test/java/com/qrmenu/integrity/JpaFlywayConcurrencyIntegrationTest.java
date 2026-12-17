package com.qrmenu.integrity;

import com.qrmenu.common.exception.BadRequestException;
import com.qrmenu.restaurant.service.RestaurantService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.enabled=true",
        "management.health.redis.enabled=false"
})
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class JpaFlywayConcurrencyIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private RestaurantService restaurantService;

    @Test
    void flywaySchemaMatchesJpaAndOnlyOneConcurrentApprovalCommits() throws Exception {
        long reviewerId = insertReviewer();
        long ownerId = insertOwner();
        long companyId = insertCompany(ownerId);
        long restaurantId = insertRestaurant(companyId, ownerId);
        long requestId = insertApprovalRequest(restaurantId, companyId, ownerId);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Callable<Void> approve = () -> {
                ready.countDown();
                if (!start.await(5, TimeUnit.SECONDS)) {
                    throw new AssertionError("Concurrent approval start timed out");
                }
                try {
                    restaurantService.approveRestaurantByRequest(requestId, reviewerId);
                    successes.incrementAndGet();
                } catch (BadRequestException expectedDuplicate) {
                    assertEquals("Restaurant approval request has already been reviewed",
                            expectedDuplicate.getMessage());
                }
                return null;
            };
            var first = executor.submit(approve);
            var second = executor.submit(approve);
            assertEquals(true, ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            assertNull(first.get(20, TimeUnit.SECONDS));
            assertNull(second.get(20, TimeUnit.SECONDS));
        }

        assertEquals(1, successes.get(), "Exactly one transition may commit");
        assertEquals("APPROVED", jdbc.queryForObject(
                "SELECT status::text FROM restaurant_approval_requests WHERE id = ?",
                String.class, requestId));
        assertEquals("ACTIVE", jdbc.queryForObject(
                "SELECT status::text FROM restaurants WHERE id = ?",
                String.class, restaurantId));
    }

    private long insertReviewer() {
        return id("""
                INSERT INTO users (email, password_hash, is_active, email_verified, global_role)
                VALUES ('reviewer-concurrency@example.test', 'hash', true, true, 'ADMIN')
                RETURNING id
                """);
    }

    private long insertOwner() {
        return id("""
                INSERT INTO users (email, password_hash, is_active, email_verified)
                VALUES ('owner-concurrency@example.test', 'hash', true, true)
                RETURNING id
                """);
    }

    private long insertCompany(long ownerId) {
        return jdbc.queryForObject("""
                INSERT INTO companies (name, slug, created_by)
                VALUES ('Concurrency Company', 'concurrency-company', ?)
                RETURNING id
                """, Long.class, ownerId);
    }

    private long insertRestaurant(long companyId, long ownerId) {
        long restaurantId = jdbc.queryForObject("""
                INSERT INTO restaurants (company_id, name, slug, created_by, status)
                VALUES (?, 'Concurrency Cafe', 'concurrency-cafe', ?, 'PENDING_APPROVAL')
                RETURNING id
                """, Long.class, companyId, ownerId);
        jdbc.update("""
                INSERT INTO menu_upload_limits
                    (restaurant_id, monthly_quota, uploads_used_this_month, period_start)
                VALUES (?, 20, 0, date_trunc('month', CURRENT_DATE))
                """, restaurantId);
        return restaurantId;
    }

    private long insertApprovalRequest(long restaurantId, long companyId, long ownerId) {
        return jdbc.queryForObject("""
                INSERT INTO restaurant_approval_requests
                    (restaurant_id, company_id, requested_by, status)
                VALUES (?, ?, ?, 'PENDING')
                RETURNING id
                """, Long.class, restaurantId, companyId, ownerId);
    }

    private long id(String sql) {
        return jdbc.queryForObject(sql, Long.class);
    }
}
