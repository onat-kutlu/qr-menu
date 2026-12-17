package com.qrmenu.storage;

import com.qrmenu.common.exception.BadRequestException;
import com.qrmenu.storage.service.LocalFileStorageService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalFileStorageServiceTest {

    private final Path storageRoot = Path.of("target", "secure-upload-tests", "local-storage")
            .toAbsolutePath().normalize();
    private final LocalFileStorageService storage = new LocalFileStorageService(storageRoot.toString());

    @AfterEach
    void cleanStorage() throws Exception {
        if (Files.exists(storageRoot)) {
            try (var paths = Files.walk(storageRoot)) {
                paths.sorted(java.util.Comparator.reverseOrder())
                        .forEach(path -> {
                            try {
                                Files.deleteIfExists(path);
                            } catch (Exception ignored) {
                            }
                        });
            }
        }
    }

    @Test
    void shouldGenerateOwnedOpaquePdfPath() {
        MockMultipartFile upload = new MockMultipartFile(
                "file", "client-name.pdf", "application/pdf", new byte[] { '%', 'P', 'D', 'F' });

        Path key = storage.savePrivatePdf(upload, 10L, "tr");

        assertTrue(key.startsWith(Path.of("menus", "private", "10", "tr")));
        assertDoesNotThrow(() -> UUID.fromString(key.getFileName().toString().replace(".pdf", "")));
        assertTrue(Files.isRegularFile(storageRoot.resolve(key)));
    }

    @Test
    void shouldGenerateOwnedOpaqueLogoPath() throws Exception {
        BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        MockMultipartFile upload = new MockMultipartFile(
                "logo", "client-name.png", "image/png", output.toByteArray());

        Path key = storage.saveLogo(upload, 10L);

        assertTrue(key.startsWith(Path.of("logos", "10")));
        assertDoesNotThrow(() -> UUID.fromString(key.getFileName().toString().replace(".png", "")));
        assertTrue(Files.isRegularFile(storageRoot.resolve(key)));
    }

    @Test
    void shouldRefuseForeignOwnedPathDuringCleanup() {
        Path foreignPdf = Path.of("menus", "private", "99", "tr", "foreign.pdf");
        Path foreignLogo = Path.of("logos", "99", "foreign.png");

        assertThrows(BadRequestException.class,
                () -> storage.deletePrivatePdf(foreignPdf, 10L, "tr"));
        assertThrows(BadRequestException.class,
                () -> storage.deleteLogo(foreignLogo, 10L));
    }
}
