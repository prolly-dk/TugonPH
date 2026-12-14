package com.barangay.system;

import jakarta.servlet.http.HttpServletRequest;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.barangay.system.AdminResidentRepository.ResidentData;

@RestController
@RequestMapping("/api/admin/residents")
public class AdminResidentController {

    private final AdminResidentRepository repository;
    private final StaffService staffService;

    public AdminResidentController(
            AdminResidentRepository repository,
            StaffService staffService) {
        this.repository = repository;
        this.staffService = staffService;
    }

    // ADMIN AUTHORIZATION
    private void requireAdmin(HttpServletRequest request) {

        long userID = StaffController.requireUser(request);

        String role = staffService.currentRole(userID);

        if (!"admin".equals(role)) {
            throw error(HttpStatus.FORBIDDEN);
        }
    }

    private ResponseStatusException error(HttpStatus status) {
        return new ResponseStatusException(
                status, "common.errors.generic");
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private String normalizeID(String id) {
        return clean(id).toUpperCase(Locale.ROOT);
    }

    // INPUT VALIDATION
    private ResidentData validate(
            String id,
            ResidentData resident) {

        String barangayID = normalizeID(id);
        String firstName = clean(resident.nameFirst());
        String middleName = clean(resident.nameMiddle());
        String lastName = clean(resident.nameLast());
        String address = clean(resident.address());

        if (barangayID.isEmpty() ||
                barangayID.length() > 13 ||
                firstName.isEmpty() ||
                firstName.length() > 100 ||
                middleName.length() > 100 ||
                lastName.isEmpty() ||
                lastName.length() > 100 ||
                address.isEmpty() ||
                address.length() > 255) {

            throw error(HttpStatus.BAD_REQUEST);
        }

        return new ResidentData(
                barangayID,
                firstName,
                middleName,
                lastName,
                address);
    }

    // CREATE
    @PostMapping(consumes = "application/json")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> create(
            @RequestBody ResidentData body,
            HttpServletRequest request) {

        requireAdmin(request);

        ResidentData resident = validate(body.brngyID(), body);

        try {
            repository.save(resident);
        } catch (DuplicateKeyException e) {
            throw error(HttpStatus.CONFLICT);
        }

        return Map.of(
                "success", true,
                "brngyID", resident.brngyID());
    }

    // READ ALL
    @GetMapping
    public List<ResidentData> readAll(
            @RequestParam(name = "limit", defaultValue = "50") int limit,
            @RequestParam(name = "offset", defaultValue = "0") int offset,
            HttpServletRequest request) {

        requireAdmin(request);

        if (limit < 1 || limit > 100 || offset < 0) {
            throw error(HttpStatus.BAD_REQUEST);
        }

        return repository.findAll(limit, offset);
    }

    // READ INDIVIDUAL
    @GetMapping("/{id}")
    public ResidentData read(
            @PathVariable("id") String id,
            HttpServletRequest request) {

        requireAdmin(request);

        return repository.findByID(normalizeID(id))
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND));
    }

    // UPDATE
    @PutMapping(value = "/{id}", consumes = "application/json")
    public Map<String, Object> update(
            @PathVariable("id") String id,
            @RequestBody ResidentData body,
            HttpServletRequest request) {

        requireAdmin(request);

        String barangayID = normalizeID(id);

        if (!clean(body.brngyID()).isEmpty() &&
                !barangayID.equals(normalizeID(body.brngyID()))) {

            throw error(HttpStatus.BAD_REQUEST);
        }

        ResidentData resident = validate(barangayID, body);

        if (!repository.update(resident)) {

            if (repository.findByID(barangayID).isEmpty()) {
                throw error(HttpStatus.NOT_FOUND);
            }

            throw error(HttpStatus.CONFLICT);
        }

        return Map.of(
                "success", true,
                "brngyID", barangayID);
    }

    // DELETE
    @DeleteMapping("/{id}")
    public Map<String, Object> delete(
            @PathVariable("id") String id,
            HttpServletRequest request) {

        requireAdmin(request);

        String barangayID = normalizeID(id);

        try {
            if (!repository.delete(barangayID)) {

                if (repository.findByID(barangayID).isEmpty()) {
                    throw error(HttpStatus.NOT_FOUND);
                }

                throw error(HttpStatus.CONFLICT);
            }
        } catch (DataIntegrityViolationException e) {
            throw error(HttpStatus.CONFLICT);
        }

        return Map.of(
                "success", true,
                "brngyID", barangayID);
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