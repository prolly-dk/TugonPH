package com.barangay.system;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.Locale;
import java.nio.charset.StandardCharsets;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@RestController
@RequestMapping("/api/auth")
public class AccountController {

    private final JdbcTemplate jdbcTemplate;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(12);

    public AccountController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public record ProfileRequest(
            String email,
            String phone,
            String currentPassword) {
    }

    public record PasswordRequest(
            String currentPassword,
            String newPassword,
            String confirmPassword) {
    }

    public record DeleteRequest(
            String currentPassword) {
    }

    private record Account(
            String email,
            String phone,
            String passwordHash,
            String authority) {
    }

    private ResponseStatusException error(HttpStatus status) {
        return new ResponseStatusException(
                status, "common.errors.generic");
    }

    private Account findAccount(long userID) {

        String sql = """
                SELECT emailAddress, phoneNumber,
                       password, authority
                FROM users
                WHERE userID = ?
                AND authority IN ('user', 'staff', 'admin')
                """;

        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new Account(
                        rs.getString("emailAddress"),
                        rs.getString("phoneNumber"),
                        rs.getString("password"),
                        rs.getString("authority")),
                userID).stream().findFirst()
                .orElseThrow(() -> error(HttpStatus.UNAUTHORIZED));
    }

    private boolean validPasswordLength(String password) {

        return password != null &&
                password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    private void verifyPassword(
            Account account,
            String password) {

        if (!validPasswordLength(password) ||
                !encoder.matches(password, account.passwordHash())) {

            throw error(HttpStatus.UNAUTHORIZED);
        }
    }

    // READ ACCOUNT DETAILS
    @GetMapping("/account")
    public Map<String, Object> read(
            HttpServletRequest request) {

        long userID = StaffController.requireUser(request);
        Account account = findAccount(userID);

        return Map.of(
                "userID", userID,
                "emailAddress", account.email(),
                "phoneNumber", account.phone(),
                "authority", account.authority());
    }

    // UPDATE CONTACT DETAILS
    @PutMapping(value = "/profile", consumes = "application/json")
    public Map<String, Object> update(
            @RequestBody ProfileRequest body,
            HttpServletRequest request) {

        long userID = StaffController.requireUser(request);
        Account account = findAccount(userID);

        verifyPassword(account, body.currentPassword());

        String email = body.email() == null
                ? ""
                : body.email().trim().toLowerCase(Locale.ROOT);

        String phone = body.phone() == null
                ? ""
                : body.phone().replaceAll("[\\s-]", "");

        if (phone.startsWith("+63")) {
            phone = "0" + phone.substring(3);
        }

        if (email.length() > 254 ||
                !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$") ||
                !phone.matches("^09[0-9]{9}$")) {

            throw error(HttpStatus.BAD_REQUEST);
        }

        String sql = """
                UPDATE users
                SET emailAddress = ?, phoneNumber = ?
                WHERE userID = ?
                AND password = ?
                AND authority IN ('user', 'staff', 'admin')
                """;

        try {

            int rows = jdbcTemplate.update(
                    sql,
                    email,
                    phone,
                    userID,
                    account.passwordHash());

            if (rows == 0) {
                throw error(HttpStatus.CONFLICT);
            }

        } catch (DuplicateKeyException e) {
            throw error(HttpStatus.CONFLICT);
        }

        return Map.of("success", true);
    }

    // CHANGE PASSWORD
    @PutMapping(value = "/password", consumes = "application/json")
    public Map<String, Object> changePassword(
            @RequestBody PasswordRequest body,
            HttpServletRequest request) {

        long userID = StaffController.requireUser(request);
        Account account = findAccount(userID);

        verifyPassword(account, body.currentPassword());

        if (!validPasswordLength(body.newPassword()) ||
                body.newPassword().length() < 8 ||
                !body.newPassword().equals(body.confirmPassword())) {

            throw error(HttpStatus.BAD_REQUEST);
        }

        String hashedPassword = encoder.encode(body.newPassword());

        String sql = """
                UPDATE users
                SET password = ?
                WHERE userID = ?
                AND password = ?
                AND authority IN ('user', 'staff', 'admin')
                """;

        int rows = jdbcTemplate.update(
                sql,
                hashedPassword,
                userID,
                account.passwordHash());

        if (rows == 0) {
            throw error(HttpStatus.CONFLICT);
        }

        request.getSession(false).invalidate();

        return Map.of(
                "success", true,
                "loginRequired", true);
    }

    // SOFT DELETE ACCOUNT
    @DeleteMapping(value = "/account", consumes = "application/json")
    public Map<String, Object> deactivate(
            @RequestBody DeleteRequest body,
            HttpServletRequest request) {

        long userID = StaffController.requireUser(request);
        Account account = findAccount(userID);

        if (!"user".equals(account.authority())) {
            throw error(HttpStatus.FORBIDDEN);
        }

        verifyPassword(account, body.currentPassword());

        String sql = """
                UPDATE users
                SET authority = 'disabled'
                WHERE userID = ?
                AND authority = 'user'
                AND password = ?
                """;

        int rows = jdbcTemplate.update(
                sql,
                userID,
                account.passwordHash());

        if (rows == 0) {
            throw error(HttpStatus.CONFLICT);
        }

        request.getSession(false).invalidate();

        return Map.of(
                "success", true,
                "deactivated", true);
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