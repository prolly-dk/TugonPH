package com.barangay.system;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@RestController
@RequestMapping("/api/requests")
public class RequestVisibilityController {

    private final JdbcTemplate jdbcTemplate;
    private final StaffService staffService;

    public RequestVisibilityController(
            JdbcTemplate jdbcTemplate,
            StaffService staffService) {
        this.jdbcTemplate = jdbcTemplate;
        this.staffService = staffService;
    }

    private record RequestData(
            String serviceType,
            String status,
            boolean hidden) {
    }

    private ResponseStatusException error(HttpStatus status) {
        return new ResponseStatusException(
                status, "common.errors.generic");
    }

    @PatchMapping("/{id}/hide")
    public Map<String, Object> hide(
            @PathVariable("id") long id,
            HttpServletRequest request) {

        long userID = StaffController.requireUser(request);

        if (!"user".equals(staffService.currentRole(userID))) {
            throw error(HttpStatus.FORBIDDEN);
        }

        RequestData serviceRequest = jdbcTemplate.query(
                """
                        SELECT servicetype, status, hiddenFromUser
                        FROM user_service_requests
                        WHERE requestid = ?
                        AND userid = ?
                        """,
                (rs, rowNum) -> new RequestData(
                        rs.getString("servicetype"),
                        rs.getString("status"),
                        rs.getBoolean("hiddenFromUser")),
                id,
                userID).stream().findFirst()
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND));

        boolean allowed = ("report".equals(serviceRequest.serviceType())
                && "resolved".equals(serviceRequest.status()))
                ||
                ("documentRequest".equals(serviceRequest.serviceType())
                        && "finished".equals(serviceRequest.status()))
                ||
                "rejected".equals(serviceRequest.status());

        if (!allowed) {
            throw error(HttpStatus.CONFLICT);
        }

        if (!serviceRequest.hidden()) {

            int rows = jdbcTemplate.update(
                    """
                            UPDATE user_service_requests
                            SET hiddenFromUser = TRUE
                            WHERE requestid = ?
                            AND userid = ?
                            AND hiddenFromUser = FALSE
                            AND (
                                (servicetype = 'report'
                                    AND status = 'resolved')
                                OR
                                (servicetype = 'documentRequest'
                                    AND status = 'finished')
                                OR
                                status = 'rejected'
                            )
                            AND EXISTS (
                                SELECT 1 FROM users
                                WHERE userID = ?
                                AND authority = 'user'
                            )
                            """,
                    id,
                    userID,
                    userID);

            if (rows != 1) {
                throw error(HttpStatus.CONFLICT);
            }
        }

        return Map.of(
                "success", true,
                "requestID", id,
                "hiddenFromUser", true);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleError(
            ResponseStatusException e) {

        return ResponseEntity
                .status(e.getStatusCode())
                .body(Map.of(
                        "error",
                        e.getReason() == null
                                ? "common.errors.generic"
                                : e.getReason()));
    }
}