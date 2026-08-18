package zw.co.clins.service;

import zw.co.clins.exception.BadRequestException;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.UUID;

/**
 * Stores uploaded bytes under a configured root directory. Storage keys are
 * generated here — a caller-supplied file name is never used as a path — so
 * traversal and collision are both impossible by construction.
 */
@Service
public class FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);

    private final Path root;

    public FileStorageService(@Value("${app.storage.path:./uploads}") String storagePath) {
        this.root = Paths.get(storagePath).toAbsolutePath().normalize();
    }

    @PostConstruct
    void init() {
        try {
            Files.createDirectories(root);
            log.info("Attachment storage root: {}", root);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot create attachment storage directory: " + root, e);
        }
    }

    /**
     * Writes the upload and returns its storage key.
     *
     * @param folder logical sub-directory, e.g. "work-order"
     */
    public String store(MultipartFile file, String folder) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("No file was uploaded");
        }

        String key = folder.toLowerCase(Locale.ROOT) + "/" + UUID.randomUUID() + extensionOf(file.getOriginalFilename());
        Path target = resolve(key);

        try {
            Files.createDirectories(target.getParent());
            try (var in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to store upload " + file.getOriginalFilename(), e);
        }
        return key;
    }

    public byte[] read(String storageKey) {
        Path path = resolve(storageKey);
        if (!Files.exists(path)) {
            throw new IllegalStateException("Stored file is missing: " + storageKey);
        }
        try {
            return Files.readAllBytes(path);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read stored file " + storageKey, e);
        }
    }

    /** Best-effort removal; a missing file is not an error. */
    public void delete(String storageKey) {
        try {
            Files.deleteIfExists(resolve(storageKey));
        } catch (IOException e) {
            log.warn("Could not delete stored file {}: {}", storageKey, e.getMessage());
        }
    }

    /** Resolves a key under the root, refusing anything that escapes it. */
    private Path resolve(String storageKey) {
        Path path = root.resolve(storageKey).normalize();
        if (!path.startsWith(root)) {
            throw new BadRequestException("Invalid storage key");
        }
        return path;
    }

    private String extensionOf(String originalName) {
        if (originalName == null) {
            return "";
        }
        int dot = originalName.lastIndexOf('.');
        if (dot < 0 || dot == originalName.length() - 1) {
            return "";
        }
        String ext = originalName.substring(dot + 1).toLowerCase(Locale.ROOT);
        // Only keep a simple alphanumeric extension; anything else is dropped.
        return ext.matches("[a-z0-9]{1,10}") ? "." + ext : "";
    }
}
