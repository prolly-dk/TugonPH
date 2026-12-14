package com.barangay.system;

import java.util.List;
import java.nio.file.Path;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RequestDeletionService {

    private final JdbcTemplate jdbcTemplate;
    private final Path uploadRoot;

    private static final Logger logger = LoggerFactory.getLogger(RequestDeletionService.class);

    public RequestDeletionService(
            JdbcTemplate jdbcTemplate,
            @Value("${tugon.upload-dir}") String uploadDir) {
        this.jdbcTemplate = jdbcTemplate;
        this.uploadRoot = Path.of(uploadDir)
                .toAbsolutePath()
                .normalize();
    }

    private record RequestData(
            String serviceType,
            String status) {
    }

    private ResponseStatusException error(HttpStatus status) {
        return new ResponseStatusException(
                status, "common.errors.generic");
    }

    @Transactional
    public List<String> deletePending(
            long userID,
            long requestID) {

        // Verify ownership and lock the request
        String selectSQL = """
                SELECT servicetype, status
                FROM user_service_requests
                WHERE requestid = ?
                AND userid = ?
                FOR UPDATE
                """;

        RequestData request = jdbcTemplate.query(
                selectSQL,
                (rs, rowNum) -> new RequestData(
                        rs.getString("servicetype"),
                        rs.getString("status")),
                requestID,
                userID).stream().findFirst()
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND));

        // Only pending requests may be deleted
        if (!"pending".equals(request.status())) {
            throw error(HttpStatus.CONFLICT);
        }

        List<String> storagePaths;
        int detailRows;

        if ("documentRequest".equals(request.serviceType())) {

            // Retrieve document file paths
            storagePaths = jdbcTemplate.queryForList(
                    """
                            SELECT storagePath
                            FROM request_files
                            WHERE requestID = ?
                            """,
                    String.class,
                    requestID);

            // Delete attachment metadata
            jdbcTemplate.update(
                    "DELETE FROM request_files WHERE requestID = ?",
                    requestID);

            // Delete document details
            detailRows = jdbcTemplate.update(
                    "DELETE FROM document_requests WHERE requestID = ?",
                    requestID);

        } else if ("report".equals(request.serviceType())) {

            // Retrieve report photo paths
            storagePaths = jdbcTemplate.queryForList(
                    """
                            SELECT storagePath
                            FROM report_photos
                            WHERE requestID = ?
                            """,
                    String.class,
                    requestID);

            // Delete report photo metadata
            jdbcTemplate.update(
                    "DELETE FROM report_photos WHERE requestID = ?",
                    requestID);

            // Delete report details
            detailRows = jdbcTemplate.update(
                    "DELETE FROM reports WHERE requestID = ?",
                    requestID);

        } else {
            throw error(HttpStatus.CONFLICT);
        }

        if (detailRows != 1) {
            throw error(HttpStatus.CONFLICT);
        }

        // Delete the parent request
        int rows = jdbcTemplate.update(
                """
                        DELETE FROM user_service_requests
                        WHERE requestid = ?
                        AND userid = ?
                        AND status = 'pending'
                        AND EXISTS (
                            SELECT 1 FROM users
                            WHERE userID = ?
                            AND authority = 'user'
                        )
                        """,
                requestID,
                userID,
                userID);

        if (rows != 1) {
            throw error(HttpStatus.CONFLICT);
        }

        return storagePaths;
    }

    // Called only after the database transaction commits
    public boolean cleanupFiles(List<String> storagePaths) {

        boolean complete = true;

        for (String storagePath : storagePaths) {

            try {

                // Accept generated storage filenames only
                if (storagePath == null ||
                        !storagePath.matches(
                                "[0-9a-fA-F-]{36}\\.(jpg|png|gif|webp|pdf)")) {

                    complete = false;
                    logger.warn("Invalid stored filename during cleanup");
                    continue;
                }

                Path base = uploadRoot.toRealPath();
                Path file = base.resolve(storagePath).normalize();

                if (!file.startsWith(base) ||
                        Files.isSymbolicLink(file) ||
                        !Files.isRegularFile(
                                file, LinkOption.NOFOLLOW_LINKS)) {

                    complete = false;
                    logger.warn("Stored file unavailable for cleanup");
                    continue;
                }

                if (!Files.deleteIfExists(file)) {
                    complete = false;
                }

            } catch (IOException | RuntimeException e) {

                complete = false;
                logger.warn("Request file cleanup failed");
            }
        }

        return complete;
    }
}