package com.qrmenu.integrity;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class FlywayMigrationStaticTest {

    @Test
    void integrityMigrationsShouldFailExplicitlyAndContainSqlAssertions() throws Exception {
        String v11 = sql("V011__reserve_restaurant_slugs_globally.sql");
        String v12 = sql("V012__make_monthly_upload_limit_authoritative.sql");
        String v13 = sql("V013__align_audit_log_identity_and_entity.sql");
        String v14 = sql("V014__enforce_menu_upload_identity_and_period.sql");

        for (String migration : List.of(v11, v12, v13, v14)) {
            assertTrue(migration.toUpperCase().contains("ALTER TABLE")
                    || migration.toUpperCase().contains("CREATE TABLE"));
        }
        assertTrue(v11.contains("RAISE EXCEPTION"));
        assertTrue(v11.contains("uk_restaurant_slugs_normalized"));
        assertTrue(v12.contains("RAISE EXCEPTION"));
        assertTrue(v12.contains("DROP COLUMN monthly_upload_quota"));
        assertTrue(v13.contains("ALTER COLUMN id TYPE BIGINT"));
        assertTrue(v13.contains("chk_audit_logs_entity_pair"));
        assertTrue(v14.contains("uk_menu_versions_file_hash"));
        assertTrue(v14.contains("chk_menu_versions_version_positive"));
    }

    private static String sql(String name) throws Exception {
        return Files.readString(Path.of("src/main/resources/db/migration", name));
    }
}
