package com.barangay.system;

import jakarta.servlet.http.HttpServletRequest;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@RestController
@RequestMapping("/api/requests")
public class RequestDeletionController {

    private final RequestDeletionService deletionService;
    private final StaffService staffService;

    public RequestDeletionController(
            RequestDeletionService deletionService,
            StaffService staffService) {
        this.deletionService = deletionService;
        this.staffService = staffService;
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(
            @PathVariable("id") long id,
            HttpServletRequest request) {

        long userID = StaffController.requireUser(request);

        String role = staffService.currentRole(userID);

        if (!"user".equals(role)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "common.errors.generic");
        }

        // Database transaction
        List<String> storagePaths = deletionService.deletePending(userID, id);

        // Database deletion has committed at this point
        boolean cleanupComplete = deletionService.cleanupFiles(storagePaths);

        return Map.of(
                "success", true,
                "requestID", id,
                "cleanupPending", !cleanupComplete);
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