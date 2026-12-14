package com.barangay.system;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.List;

@Service
public class FileStorageService {
    public static final long MAX_SIZE = 5L * 1024 * 1024;
    private final Path root;

    public FileStorageService(@Value("${tugon.upload-dir:${user.home}/.tugon/uploads}") String directory) {
        root = Path.of(directory).toAbsolutePath().normalize();
    }

    public record StoredFile(String field, String fileName, String storagePath,
            String mimeType, long fileSize) {
    }

    public StoredFile store(String field, MultipartFile file, boolean imagesOnly) {
        if (file == null || file.isEmpty())
            throw invalid();
        if (file.getSize() > MAX_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "common.errors.fileTooBig");
        }
        Path target = null;
        try {
            byte[] header;
            try (InputStream in = file.getInputStream()) {
                header = in.readNBytes(12);
            }
            String mime = detect(header);
            if (mime == null || (imagesOnly && !mime.startsWith("image/")))
                throw invalid();
            String extension = switch (mime) {
                case "image/jpeg" -> ".jpg";
                case "image/png" -> ".png";
                case "image/gif" -> ".gif";
                case "image/webp" -> ".webp";
                default -> ".pdf";
            };
            Files.createDirectories(root);
            String key = UUID.randomUUID() + extension;
            target = root.resolve(key);
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target);
            }
            long size = Files.size(target);
            if (size == 0)
                throw invalid();
            if (size > MAX_SIZE)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "common.errors.fileTooBig");
            String name = file.getOriginalFilename();
            if (name == null)
                name = "upload" + extension;
            name = name.replace('\\', '/');
            name = name.substring(name.lastIndexOf('/') + 1).replaceAll("\\p{Cntrl}", "").trim();
            if (name.isEmpty())
                name = "upload" + extension;
            if (name.length() > 255)
                name = name.substring(0, 255);
            return new StoredFile(field, name, key, mime, size);
        } catch (IOException e) {
            deletePath(target);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "common.errors.generic", e);
        } catch (RuntimeException e) {
            deletePath(target);
            throw e;
        }
    }

    private static boolean starts(byte[] data, int offset, int... signature) {
        if (data.length < offset + signature.length)
            return false;
        for (int i = 0; i < signature.length; i++) {
            if ((data[offset + i] & 255) != signature[i])
                return false;
        }
        return true;
    }

    private static String detect(byte[] b) {
        if (starts(b, 0, 255, 216, 255))
            return "image/jpeg";
        if (starts(b, 0, 137, 80, 78, 71, 13, 10, 26, 10))
            return "image/png";
        if (starts(b, 0, 71, 73, 70, 56, 55, 97) || starts(b, 0, 71, 73, 70, 56, 57, 97))
            return "image/gif";
        if (starts(b, 0, 82, 73, 70, 70) && starts(b, 8, 87, 69, 66, 80))
            return "image/webp";
        if (starts(b, 0, 37, 80, 68, 70, 45))
            return "application/pdf";
        return null;
    }

    public void deleteAll(List<StoredFile> files) {
        for (StoredFile file : files)
            deletePath(root.resolve(file.storagePath()));
    }

    private void deletePath(Path path) {
        if (path == null || !path.normalize().startsWith(root))
            return;
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            System.err.println("Tugon upload cleanup failed: " + path.getFileName());
        }
    }

    private static ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "common.errors.generic");
    }
}
