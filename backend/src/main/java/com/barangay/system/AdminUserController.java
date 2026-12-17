package com.barangay.system;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private final JdbcTemplate jdbc;
    private final StaffService staffService;

    public AdminUserController(
            JdbcTemplate jdbc,
            StaffService staffService) {
        this.jdbc = jdbc;
        this.staffService = staffService;
    }

    // Safe account information without passwords
    public record UserData(
            long userID,
            String authority,
            String brngyID,
            String emailAddress,
            String phoneNumber,
            String nameFirst,
            String nameMiddle,
            String nameLast,
            String address) {
    }

    public record AuthorityRequest(String authority) {
    }

    // ADMIN AUTHORIZATION
    private long requireAdmin(HttpServletRequest request) {

        long userID = StaffController.requireUser(request);

        if (!"admin".equals(staffService.currentRole(userID))) {
            throw error(HttpStatus.FORBIDDEN);
        }

        return userID;
    }

    // GET REGISTERED USER ACCOUNTS
    @GetMapping
    public List<UserData> readAll(
            @RequestParam(name = "limit",
                    defaultValue = "50") int limit,
            @RequestParam(name = "offset",
                    defaultValue = "0") int offset,
            HttpServletRequest request,
            HttpServletResponse response) {

        requireAdmin(request);

        if (limit < 1 || limit > 100 || offset < 0) {
            throw error(HttpStatus.BAD_REQUEST);
        }

        response.setHeader("Cache-Control", "no-store");

        return jdbc.query("""
                SELECT userID, authority, brngyID,
                       emailAddress, phoneNumber,
                       nameFirst, nameMiddle, nameLast,
                       address
                FROM users
                ORDER BY userID
                LIMIT ? OFFSET ?
                """,
                (rs, rowNum) -> new UserData(
                        rs.getLong("userID"),
                        rs.getString("authority"),
                        rs.getString("brngyID"),
                        rs.getString("emailAddress"),
                        rs.getString("phoneNumber"),
                        rs.getString("nameFirst"),
                        rs.getString("nameMiddle"),
                        rs.getString("nameLast"),
                        rs.getString("address")),
                limit, offset);
    }

    // PROMOTE, DEMOTE, DISABLE, OR ENABLE ACCOUNTS
    @PatchMapping(
            value = "/{id}/authority",
            consumes = "application/json")
    public Map<String, Object> updateAuthority(
            @PathVariable("id") long id,
            @RequestBody AuthorityRequest body,
            HttpServletRequest request) {

        long adminID = requireAdmin(request);

        String newAuthority = body.authority();

        // Allowed target authorities
        if (!"user".equals(newAuthority) &&
                !"staff".equals(newAuthority) &&
                !"disabled".equals(newAuthority)) {

            throw error(HttpStatus.BAD_REQUEST);
        }

        // Prevent self-demotion
        if (id == adminID) {
            throw error(HttpStatus.FORBIDDEN);
        }

        String currentAuthority = jdbc.query("""
                SELECT authority
                FROM users
                WHERE userID = ?
                """,
                (rs, rowNum) -> rs.getString("authority"),
                id).stream().findFirst()
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND));

        // Protect administrator accounts
        if (!"user".equals(currentAuthority) &&
                !"staff".equals(currentAuthority) &&
                !"disabled".equals(currentAuthority)) {

        throw error(HttpStatus.FORBIDDEN);
        }

        // Restore disabled accounts as regular users only
        if ("disabled".equals(currentAuthority) &&
                !"user".equals(newAuthority)) {

        throw error(HttpStatus.BAD_REQUEST);
        }

        if (!currentAuthority.equals(newAuthority)) {

            int changed = jdbc.update("""
                    UPDATE users
                    SET authority = ?
                    WHERE userID = ?
                    AND authority = ?
                    """,
                    newAuthority,
                    id,
                    currentAuthority);

            if (changed != 1) {
                throw error(HttpStatus.CONFLICT);
            }
        }

        return Map.of(
                "success", true,
                "userID", id,
                "authority", newAuthority);
    }

    private ResponseStatusException error(HttpStatus status) {
        return new ResponseStatusException(
                status, "common.errors.generic");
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