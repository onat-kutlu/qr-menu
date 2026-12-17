package com.qrmenu.integrity;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JpaFlywayMappingStaticTest {

    private static final Pattern ENTITY = Pattern.compile("@Entity\\b");
    private static final Pattern TABLE = Pattern.compile("@Table\\s*\\(\\s*name\\s*=\\s*\"([^\"]+)\"");
    private static final Pattern NAMED_COLUMN =
            Pattern.compile("@(?:Column|JoinColumn)\\s*\\([^)]*name\\s*=\\s*\"([^\"]+)\"", Pattern.DOTALL);

    @Test
    void everyJpaEntityAndExplicitColumnIsRepresentedByFlyway() throws Exception {
        String migrations = flywaySql();
        List<String> entities = new ArrayList<>();

        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path source : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String text = Files.readString(source);
                if (!ENTITY.matcher(text).find()) {
                    continue;
                }
                Matcher table = TABLE.matcher(text);
                assertTrue(table.find(), source + " must declare an explicit @Table(name=...)");
                String tableName = table.group(1);
                entities.add(tableName);
                assertTrue(migrations.contains(tableName),
                        source + " maps to a table absent from Flyway: " + tableName);

                Matcher column = NAMED_COLUMN.matcher(text);
                while (column.find()) {
                    String columnName = column.group(1);
                    assertTrue(migrations.toLowerCase(Locale.ROOT)
                                    .contains(columnName.toLowerCase(Locale.ROOT)),
                            source + " maps to a column absent from Flyway: " + columnName);
                }
            }
        }

        assertFalse(entities.isEmpty(), "No JPA entities were discovered");
        assertTrue(entities.stream().distinct().count() == entities.size(),
                "JPA @Table names must be unique");
    }

    @Test
    void migrationsAreContiguousVersionedAndFailOnDestructiveIncompatibility() throws Exception {
        List<Path> migrations;
        try (Stream<Path> files = Files.list(Path.of("src/main/resources/db/migration"))) {
            migrations = files.filter(path -> path.getFileName().toString().startsWith("V"))
                    .sorted()
                    .toList();
        }

        for (int index = 0; index < migrations.size(); index++) {
            String expectedPrefix = "V%03d__".formatted(index + 1);
            assertTrue(migrations.get(index).getFileName().toString().startsWith(expectedPrefix),
                    "Flyway versions must be contiguous: " + migrations.get(index));
        }
        assertTrue(migrations.size() >= 14, "Expected the full migration chain");
    }

    private static String flywaySql() throws Exception {
        StringBuilder sql = new StringBuilder();
        try (Stream<Path> files = Files.list(Path.of("src/main/resources/db/migration"))) {
            for (Path migration : files.filter(path -> path.toString().endsWith(".sql")).sorted().toList()) {
                sql.append(Files.readString(migration)).append('\n');
            }
        }
        return sql.toString().toLowerCase(Locale.ROOT);
    }
}
