package com.barangay.system;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationRepository notifications;
    private final StaffService staffService;

    public NotificationController(
        NotificationRepository notifications,
        StaffService staffService
    ) {
        this.notifications = notifications;
        this.staffService = staffService;
    }

    @GetMapping
    public List<NotificationRepository.NotificationData> list(
        HttpServletRequest request
    ) {
        long userID = StaffController.requireUser(request);

        if (!"user".equals(staffService.currentRole(userID))) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "common.errors.generic"
            );
        }

        return notifications.findByUserID(userID);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleError(
        ResponseStatusException e
    ) {
        return ResponseEntity
            .status(e.getStatusCode())
            .body(Map.of(
                "error",
                e.getReason() == null
                    ? "common.errors.generic"
                    : e.getReason()
            ));
    }
}