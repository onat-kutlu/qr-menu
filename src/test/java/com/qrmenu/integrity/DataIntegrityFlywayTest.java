package com.qrmenu.integrity;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers(disabledWithoutDocker = true)
class DataIntegrityFlywayTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Test
    void shouldMigrateAndEnforceIntegrityConstraints() throws Exception {
        Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .locations("classpath:db/migration")
                .load()
                .migrate();

        try (Connection connection = DriverManager.getConnection(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
             Statement statement = connection.createStatement()) {
            assertEquals("bigint", columnType(statement, "audit_logs", "id"));
            assertEquals(1, count(statement, "menu_upload_limits", "period_start"));
            assertEquals(0, countConstraints(statement, "restaurants", "monthly_upload_quota"));
            assertEquals(1, countIndexes(statement, "restaurants", "uk_restaurants_slug_normalized"));
            assertEquals(1, countIndexes(statement, "restaurant_slugs", "uk_restaurant_slugs_normalized"));
            assertEquals(1, countIndexes(statement, "menu_versions", "uk_menu_versions_file_hash"));

            long restaurantId = seedRestaurant(statement);
            try {
                statement.executeUpdate("""
                        INSERT INTO restaurant_slugs (restaurant_id, slug, state)
                        VALUES (%d, ' invalid', 'CURRENT')
                        """.formatted(restaurantId));
                throw new AssertionError("restaurant slug whitespace check was not enforced");
            } catch (java.sql.SQLException expected) {
                assertTrue(expected.getMessage().contains("chk_restaurant_slugs_slug"));
            }
        }
    }
    private static long seedRestaurant(Statement statement) throws Exception {
        statement.executeUpdate("""
                INSERT INTO users (email, password_hash) VALUES ('migration@example.test', 'hash')
                """);
        statement.executeUpdate("""
                INSERT INTO companies (name, slug, created_by)
                SELECT 'Migration Company', 'migration-company', id
                FROM users WHERE email = 'migration@example.test'
                """);
        try (ResultSet result = statement.executeQuery("""
                INSERT INTO restaurants (company_id, name, slug, created_by)
                SELECT company.id, 'Migration Restaurant', 'migration-restaurant', users.id
                FROM companies company, users users
                WHERE company.slug = 'migration-company' AND users.email = 'migration@example.test'
                RETURNING id
                """)) {
            assertTrue(result.next());
            return result.getLong(1);
        }
    }
    private static String columnType(Statement statement, String table, String column) throws Exception {
        try (ResultSet result = statement.executeQuery("""
                SELECT data_type
                FROM information_schema.columns
                WHERE table_schema = 'public'
                  AND table_name = '%s'
                  AND column_name = '%s'
                """.formatted(table, column))) {
            assertTrue(result.next());
            return result.getString(1);
        }
    }

    private static int count(Statement statement, String table, String column) throws Exception {
        try (ResultSet result = statement.executeQuery("""
                SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = '%s' AND column_name = '%s'
                """.formatted(table, column))) {
            result.next();
            return result.getInt(1);
        }
    }

    private static int countConstraints(Statement statement, String table, String column) throws Exception {
        try (ResultSet result = statement.executeQuery("""
                SELECT COUNT(*)
                FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = '%s' AND column_name = '%s'
                """.formatted(table, column))) {
            result.next();
            return result.getInt(1);
        }
    }

    private static int countIndexes(Statement statement, String table, String index) throws Exception {
        try (ResultSet result = statement.executeQuery("""
                SELECT COUNT(*) FROM pg_indexes
                WHERE schemaname = 'public' AND tablename = '%s' AND indexname = '%s'
                """.formatted(table, index))) {
            result.next();
            return result.getInt(1);
        }
    }
}
