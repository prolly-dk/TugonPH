package com.barangay.system;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

@RestController
@RequestMapping("/api/files")
public class FileController {
    private final JdbcTemplate jdbc;
    private final StaffService staff;
    private final Path root;
    private static final Set<String> IMAGE_TYPES = Set.of("image/jpeg", "image/png", "image/gif", "image/webp");

    public FileController(JdbcTemplate jdbc, StaffService staff,
            @Value("${tugon.upload-dir:${user.home}/.tugon/uploads}") String directory) {
        this.jdbc = jdbc;
        this.staff = staff;
        this.root = Path.of(directory).toAbsolutePath().normalize();
    }

    private record FileInfo(long owner, String key, String mime) {
    }

    @GetMapping("/documents/{id}")
    public ResponseEntity<Resource> document(@PathVariable("id") long id, HttpServletRequest request) {
        return serve(id, false, StaffController.requireUser(request));
    }

    @GetMapping("/photos/{id}")
    public ResponseEntity<Resource> photo(@PathVariable("id") long id, HttpServletRequest request) {
        return serve(id, true, StaffController.requireUser(request));
    }

    private ResponseEntity<Resource> serve(long id, boolean photo, long actor) {
        String role = staff.currentRole(actor);
        String sql = photo ? """
                SELECT r.userid, f.storagePath, f.mimeType FROM report_photos f
                JOIN user_service_requests r ON r.requestid = f.requestID WHERE f.photoID = ?
                """ : """
                SELECT r.userid, f.storagePath, f.mimeType FROM request_files f
                JOIN user_service_requests r ON r.requestid = f.requestID WHERE f.fileID = ?
                """;
        FileInfo info = jdbc.query(sql, (rs, n) -> new FileInfo(rs.getLong("userid"),
                rs.getString("storagePath"), rs.getString("mimeType")), id).stream().findFirst()
                .orElseThrow(() -> StaffService.error(HttpStatus.NOT_FOUND));
        if (info.owner() != actor && !staff.isStaff(role))
            throw StaffService.error(HttpStatus.NOT_FOUND);
        if (!IMAGE_TYPES.contains(info.mime()) && (photo || !"application/pdf".equals(info.mime()))) {
            throw StaffService.error(HttpStatus.NOT_FOUND);
        }
        if (info.key() == null || !info.key().matches("[0-9a-fA-F-]{36}\\.(jpg|png|gif|webp|pdf)")) {
            throw StaffService.error(HttpStatus.NOT_FOUND);
        }
        try {
            Path base = root.toRealPath();
            Path path = base.resolve(info.key()).normalize();
            if (!path.startsWith(base) || Files.isSymbolicLink(path)
                    || !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)
                    || !path.toRealPath().startsWith(base))
                throw StaffService.error(HttpStatus.NOT_FOUND);
            // Use a generated safe filename. Documents download; report photos can display
            // inline.
            ContentDisposition disposition = (photo ? ContentDisposition.inline() : ContentDisposition.attachment())
                    .filename(info.key()).build();
            return ResponseEntity.ok().contentType(MediaType.parseMediaType(info.mime()))
                    .contentLength(Files.size(path)).header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                    .header("X-Content-Type-Options", "nosniff").header("Cache-Control", "private, no-store")
                    .body(new FileSystemResource(path));
        } catch (IOException e) {
            throw StaffService.error(HttpStatus.NOT_FOUND);
        }
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> error(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("error",
                e.getReason() == null ? "common.errors.generic" : e.getReason()));
    }
}
