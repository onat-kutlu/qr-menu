package com.qrmenu.storage;

import com.qrmenu.common.exception.BadRequestException;
import com.qrmenu.storage.service.StoragePathValidator;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StoragePathValidatorTest {

    @Test
    void shouldResolvePathInsideStorageRoot() {
        String storageRoot = Path.of("target", "secure-upload-tests", "storage")
                .toAbsolutePath().toString();
        StoragePathValidator validator = new StoragePathValidator(storageRoot);

        assertEquals(Path.of(storageRoot, "menus", "menu.pdf"),
                validator.resolve("menus/menu.pdf"));
    }

    @Test
    void shouldRejectPathTraversal() {
        StoragePathValidator validator = new StoragePathValidator(
                Path.of("target", "secure-upload-tests", "storage").toString());

        assertThrows(BadRequestException.class, () -> validator.resolve("../outside.pdf"));
    }

    @Test
    void shouldRejectKnownForeignMenuPrefix() {
        StoragePathValidator validator = validator();

        assertThrows(BadRequestException.class, () -> validator.resolveMenu(
                "menus/private/99/tr/foreign.pdf", 10L, "tr"));
    }

    @Test
    void shouldRejectKnownForeignLogoPrefix() {
        StoragePathValidator validator = validator();

        assertThrows(BadRequestException.class, () -> validator.resolveLogo(
                "logos/99/foreign.png", 10L));
    }

    @Test
    void shouldRejectInvalidOwnedPrefix() {
        StoragePathValidator validator = validator();

        assertThrows(BadRequestException.class, () -> validator.resolveMenu(
                "public/menus/10/tr/foreign.pdf", 10L, "tr"));
        assertThrows(BadRequestException.class, () -> validator.resolveLogo(
                "logos/10/../99/foreign.png", 10L));
    }

    private StoragePathValidator validator() {
        return new StoragePathValidator(
                Path.of("target", "secure-upload-tests", "storage").toString());
    }
}
