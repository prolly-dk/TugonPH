package com.barangay.system;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.nio.charset.StandardCharsets;
import java.net.URI;
import java.util.Map;

@RestController
@RequestMapping("/api/staff/news")
public class StaffNewsController {

    private final NewsRepository newsRepository;
    private final StaffService staffService;

    public StaffNewsController(
            NewsRepository newsRepository,
            StaffService staffService) {
        this.newsRepository = newsRepository;
        this.staffService = staffService;
    }

    public record NewsRequest(
            String headline,
            String summary,
            String body,
            String imageUrl,
            String imageAlt,
            LocalDate datePublished) {
    }

    // Check staff or admin authority
    private long requireStaff(HttpServletRequest request) {

        long userID = StaffController.requireUser(request);

        String role = staffService.currentRole(userID);

        if (!staffService.isStaff(role)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "common.errors.generic");
        }

        return userID;
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private ResponseStatusException invalid() {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "common.errors.generic");
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "common.errors.generic");
    }

    // Validate news information
    private News validate(NewsRequest request) {

        String headline = clean(request.headline());
        String summary = clean(request.summary());
        String body = clean(request.body());
        String imageUrl = clean(request.imageUrl());
        String imageAlt = clean(request.imageAlt());

        if (headline.isEmpty() || headline.length() > 255 ||
                summary.isEmpty() || summary.length() > 500 ||
                body.isEmpty() ||
                body.getBytes(StandardCharsets.UTF_8).length > 60000 ||
                imageUrl.length() > 512 ||
                imageAlt.length() > 255 ||
                request.datePublished() == null) {

            throw invalid();
        }

        // Allow HTTPS images or local assets
        if (!imageUrl.isEmpty()) {
            try {
                URI uri = URI.create(imageUrl);

                boolean https = "https".equalsIgnoreCase(uri.getScheme()) &&
                        uri.getHost() != null &&
                        uri.getUserInfo() == null;

                boolean local = imageUrl.startsWith("/assets/") &&
                        !imageUrl.contains("..") &&
                        !imageUrl.contains("\\");

                if (!https && !local) {
                    throw invalid();
                }

            } catch (IllegalArgumentException e) {
                throw invalid();
            }
        }

        return new News(
                null,
                headline,
                summary,
                body,
                imageUrl.isEmpty() ? null : imageUrl,
                imageAlt.isEmpty() ? null : imageAlt,
                request.datePublished());
    }

    // CREATE
    @PostMapping(consumes = "application/json")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> create(
            @RequestBody NewsRequest body,
            HttpServletRequest request) {

        long userID = requireStaff(request);

        News news = validate(body);

        long newsID = newsRepository.save(news, userID);

        return Map.of(
                "success", true,
                "newsID", newsID);
    }

    // READ
    @GetMapping("/{id}")
    public News read(
            @PathVariable("id") long id,
            HttpServletRequest request) {

        requireStaff(request);

        return newsRepository.findByID(id)
                .orElseThrow(() -> notFound());
    }

    // UPDATE
    @PutMapping(value = "/{id}", consumes = "application/json")
    public Map<String, Object> update(
            @PathVariable("id") long id,
            @RequestBody NewsRequest body,
            HttpServletRequest request) {

        requireStaff(request);

        News news = validate(body);

        if (!newsRepository.update(id, news)) {
            throw notFound();
        }

        return Map.of(
                "success", true,
                "newsID", id);
    }

    // DELETE
    @DeleteMapping("/{id}")
    public Map<String, Object> delete(
            @PathVariable("id") long id,
            HttpServletRequest request) {

        requireStaff(request);

        if (!newsRepository.delete(id)) {
            throw notFound();
        }

        return Map.of(
                "success", true,
                "newsID", id);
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