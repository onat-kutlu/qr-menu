package com.qrmenu.storage.service;

import com.qrmenu.common.exception.BadRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;
import javax.imageio.ImageIO;

@Service
public class LocalFileStorageService {

    private final Path storageRoot;

    public LocalFileStorageService(@Value("${app.storage.path:storage}") String storagePath) {
        this.storageRoot = Path.of(storagePath).toAbsolutePath().normalize();
    }

    public Path savePrivatePdf(MultipartFile file, Long restaurantId, String language) {
        requireRestaurantId(restaurantId);
        String safeLanguage = language == null ? "" : language.trim().toLowerCase(Locale.ROOT);
        if (!safeLanguage.matches("^[a-z]{2}$")) {
            throw new BadRequestException("Invalid menu language");
        }
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Invalid PDF upload");
        }
        Path relativeDirectory = Path.of("menus", "private", String.valueOf(restaurantId), safeLanguage);
        Path directory = storageRoot.resolve(relativeDirectory).normalize();
        requireOwnedPrefix(directory, relativeDirectory, "Invalid PDF upload");
        try {
            Files.createDirectories(storageRoot);
            Files.createDirectories(directory);
            requireRealOwnedDirectory(directory);
            Path target = directory.resolve(UUID.randomUUID() + ".pdf").normalize();
            file.transferTo(target);
            return relativeDirectory.resolve(target.getFileName());
        } catch (IOException ex) {
            throw new BadRequestException("Unable to store uploaded PDF");
        }
    }

    public Path saveLogo(MultipartFile file, Long restaurantId) {
        requireRestaurantId(restaurantId);
        if (file == null || file.isEmpty() || file.getSize() > 2L * 1024 * 1024) {
            throw new BadRequestException("Logo must be present and smaller than 2MB");
        }
        try {
            String extension = switch (file.getContentType() == null ? "" : file.getContentType()) {
                case "image/png" -> ".png";
                case "image/jpeg" -> ".jpg";
                case "image/webp" -> ".webp";
                default -> throw new BadRequestException("Only PNG, JPEG or WEBP logos are allowed");
            };
            byte[] bytes = file.getBytes();
            validateLogoSignature(bytes, extension);
            if (!".webp".equals(extension) && ImageIO.read(new ByteArrayInputStream(bytes)) == null) {
                throw new BadRequestException("Logo must be a valid image");
            }
            Path relativeDirectory = Path.of("logos", String.valueOf(restaurantId));
            Path directory = storageRoot.resolve(relativeDirectory).normalize();
            requireOwnedPrefix(directory, relativeDirectory, "Invalid logo path");
            Files.createDirectories(storageRoot);
            Files.createDirectories(directory);
            requireRealOwnedDirectory(directory);
            Path target = directory.resolve(UUID.randomUUID() + extension).normalize();
            file.transferTo(target);
            return relativeDirectory.resolve(target.getFileName());
        } catch (IOException ex) {
            throw new BadRequestException("Unable to store logo");
        }
    }

    public void deletePrivatePdf(Path storedPath, Long restaurantId, String language) {
        deleteOwned(storedPath, resolveMenuPath(storedPath, restaurantId, language));
    }

    public void deleteLogo(Path storedPath, Long restaurantId) {
        deleteOwned(storedPath, resolveLogoPath(storedPath, restaurantId));
    }

    private Path resolveMenuPath(Path storedPath, Long restaurantId, String language) {
        requireRestaurantId(restaurantId);
        String safeLanguage = language == null ? "" : language.trim().toLowerCase(Locale.ROOT);
        if (!safeLanguage.matches("^[a-z]{2}$")) {
            throw new BadRequestException("Invalid menu language");
        }
        Path relativePrefix = Path.of("menus", "private", String.valueOf(restaurantId), safeLanguage);
        return resolveOwned(storedPath, relativePrefix);
    }

    private Path resolveLogoPath(Path storedPath, Long restaurantId) {
        requireRestaurantId(restaurantId);
        return resolveOwned(storedPath, Path.of("logos", String.valueOf(restaurantId)));
    }

    private Path resolveOwned(Path storedPath, Path relativePrefix) {
        if (storedPath == null) {
            throw new BadRequestException("Stored file path is required");
        }
        Path candidate = (storedPath.isAbsolute() ? storedPath : storageRoot.resolve(storedPath))
                .toAbsolutePath().normalize();
        Path expected = storageRoot.resolve(relativePrefix).normalize();
        if (!candidate.startsWith(expected)) {
            throw new BadRequestException("Stored file path does not belong to the restaurant");
        }
        if (Files.exists(candidate)) {
            try {
                Path realRoot = storageRoot.toRealPath();
                Path realPrefix = expected.toRealPath();
                Path expectedRealPrefix = realRoot.resolve(storageRoot.relativize(expected)).normalize();
                if (!realPrefix.equals(expectedRealPrefix) || !candidate.toRealPath().startsWith(realPrefix)) {
                    throw new BadRequestException("Stored file path does not belong to the restaurant");
                }
            } catch (IOException ex) {
                throw new BadRequestException("Stored file path could not be resolved safely");
            }
        }
        return candidate;
    }

    private void deleteOwned(Path suppliedPath, Path resolvedPath) {
        try {
            Files.deleteIfExists(resolvedPath);
        } catch (IOException ex) {
            throw new BadRequestException("Unable to delete stored file: " + suppliedPath);
        }
    }

    private void requireOwnedPrefix(Path path, Path relativePrefix, String message) {
        Path expected = storageRoot.resolve(relativePrefix).normalize();
        if (!path.normalize().startsWith(expected)) {
            throw new BadRequestException(message);
        }
    }

    private void requireRealOwnedDirectory(Path directory) throws IOException {
        Path realRoot = storageRoot.toRealPath();
        Path realDirectory = directory.toRealPath();
        if (!realDirectory.startsWith(realRoot)
                || !realDirectory.equals(realRoot.resolve(storageRoot.relativize(directory)).normalize())) {
            throw new BadRequestException("Storage directory must not contain symbolic links");
        }
    }

    private void validateLogoSignature(byte[] bytes, String extension) {
        boolean valid = switch (extension) {
            case ".png" -> hasBytes(bytes,
                    (byte) 0x89, (byte) 0x50, (byte) 0x4e, (byte) 0x47,
                    (byte) 0x0d, (byte) 0x0a, (byte) 0x1a, (byte) 0x0a);
            case ".jpg" -> hasBytes(bytes, (byte) 0xff, (byte) 0xd8, (byte) 0xff);
            case ".webp" -> bytes.length >= 12
                    && hasBytes(bytes, (byte) 'R', (byte) 'I', (byte) 'F', (byte) 'F')
                    && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
            default -> false;
        };
        if (!valid) {
            throw new BadRequestException("Logo content does not match its declared type");
        }
    }

    private boolean hasBytes(byte[] bytes, byte... signature) {
        if (bytes.length < signature.length) {
            return false;
        }
        for (int index = 0; index < signature.length; index++) {
            if (bytes[index] != signature[index]) {
                return false;
            }
        }
        return true;
    }

    private void requireRestaurantId(Long restaurantId) {
        if (restaurantId == null || restaurantId <= 0) {
            throw new BadRequestException("Invalid restaurant ID");
        }
    }
}
