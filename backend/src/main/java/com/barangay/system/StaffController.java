package com.barangay.system;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/staff/requests")
public class StaffController {
    private final StaffService service;

    public StaffController(StaffService service) {
        this.service = service;
    }

    static long requireUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute("profile") instanceof AuthService.Profile profile)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "login.errors.unauthorized");
        }
        return profile.userID();
    }

    @GetMapping
    public List<Map<String, Object>> list(HttpServletRequest request) {
        return service.list(requireUser(request));
    }

    @GetMapping("/{id}")
    public Map<String, Object> detail(@PathVariable("id") long id, HttpServletRequest request) {
        return service.detail(requireUser(request), id);
    }

    public record StatusRequest(Long request_id, String status, String reason) {
    }

    @PatchMapping(value = "/{id}/status", consumes = "application/json")
    public Map<String, Object> status(@PathVariable("id") long id, @RequestBody StatusRequest body,
            HttpServletRequest request) {
        long actor = requireUser(request);
        if (body.request_id() != null && body.request_id() != id)
            throw StaffService.error(HttpStatus.BAD_REQUEST);
        service.updateStatus(actor, id, body.status(), body.reason());
        return Map.of("success", true, "requestID", id, "status", body.status());
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> error(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("error",
                e.getReason() == null ? "common.errors.generic" : e.getReason()));
    }
}
