package com.qrmenu.storage.service;

import com.qrmenu.common.exception.BadRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Locale;

@Component
public class StoragePathValidator {

    private final Path storageRoot;

    public StoragePathValidator(@Value("${app.storage.path:storage}") String storagePath) {
        this.storageRoot = Path.of(storagePath).toAbsolutePath().normalize();
    }

    public Path resolve(String suppliedPath) {
        if (suppliedPath == null || suppliedPath.isBlank()) {
            throw new BadRequestException("File path is required");
        }
        try {
            Path candidate = Path.of(suppliedPath);
            Path resolved = (candidate.isAbsolute() ? candidate : storageRoot.resolve(candidate))
                    .toAbsolutePath().normalize();
            if (!resolved.startsWith(storageRoot)) {
                throw new BadRequestException("File path must stay inside application storage");
            }
            return resolved;
        } catch (InvalidPathException ex) {
            throw new BadRequestException("Invalid file path");
        }
    }

    public Path resolveMenu(String suppliedPath, Long restaurantId, String language) {
        requireRestaurantId(restaurantId);
        String safeLanguage = language == null ? "" : language.trim().toLowerCase(Locale.ROOT);
        if (!safeLanguage.matches("^[a-z]{2}$")) {
            throw new BadRequestException("Invalid menu language");
        }
        Path expectedPrefix = storageRoot.resolve("menus").resolve("private")
                .resolve(String.valueOf(restaurantId)).resolve(safeLanguage);
        return resolveUnder(suppliedPath, expectedPrefix, "Menu");
    }

    public Path resolveLogo(String suppliedPath, Long restaurantId) {
        requireRestaurantId(restaurantId);
        Path expectedPrefix = storageRoot.resolve("logos").resolve(String.valueOf(restaurantId));
        return resolveUnder(suppliedPath, expectedPrefix, "Logo");
    }

    private Path resolveUnder(String suppliedPath, Path expectedPrefix, String fileType) {
        Path resolved = resolve(suppliedPath);
        Path normalizedPrefix = expectedPrefix.normalize();
        if (!resolved.startsWith(normalizedPrefix)) {
            throw new BadRequestException(fileType + " path does not belong to the restaurant");
        }
        if (Files.exists(resolved)) {
            try {
                Path realRoot = storageRoot.toRealPath();
                Path realPrefix = normalizedPrefix.toRealPath();
                Path expectedRealPrefix = realRoot.resolve(storageRoot.relativize(normalizedPrefix)).normalize();
                if (!realPrefix.equals(expectedRealPrefix) || !resolved.toRealPath().startsWith(realPrefix)) {
                    throw new BadRequestException(fileType + " path does not belong to the restaurant");
                }
            } catch (java.io.IOException ex) {
                throw new BadRequestException(fileType + " path could not be resolved safely");
            }
        }
        return resolved;
    }

    private void requireRestaurantId(Long restaurantId) {
        if (restaurantId == null || restaurantId <= 0) {
            throw new BadRequestException("Invalid restaurant ID");
        }
    }
}
