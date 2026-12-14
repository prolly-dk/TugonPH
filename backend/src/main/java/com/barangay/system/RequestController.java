package com.barangay.system;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionBindingEvent;
import jakarta.servlet.http.HttpSessionBindingListener;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/requests")
public class RequestController {
    private static final String DRAFT = "documentRequestDraft";
    private final RequestService service;
    private final FileStorageService storage;

    public RequestController(RequestService service, FileStorageService storage) {
        this.service = service;
        this.storage = storage;
    }

    // Remove abandoned draft files when the session expires, logs out, or replaces
    // a draft.
    private static class SessionDraft implements HttpSessionBindingListener {
        final long owner;
        final RequestService.DocumentDraft data;
        final FileStorageService storage;
        boolean retained;
        boolean closed;

        SessionDraft(long owner, RequestService.DocumentDraft data, FileStorageService storage) {
            this.owner = owner;
            this.data = data;
            this.storage = storage;
        }

        @Override
        public synchronized void valueUnbound(HttpSessionBindingEvent event) {
            closed = true;
            if (!retained)
                storage.deleteAll(data.files());
        }
    }

    private AuthService.Profile requireProfile(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute("profile") instanceof AuthService.Profile profile)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "login.errors.unauthorized");
        }
        return profile;
    }

    @GetMapping
    public List<ServiceRequest> mine(HttpServletRequest request) {
        return service.findMine(requireProfile(request).userID());
    }

    @GetMapping("/{id}")
    public Map<String, Object> detail(@PathVariable("id") long id, HttpServletRequest request) {
        return service.findMyRequest(requireProfile(request).userID(), id);
    }

    @PostMapping(value = "/documents/requirements", consumes = "multipart/form-data")
    public Map<String, Object> requirements(MultipartHttpServletRequest request) {
        long owner = requireProfile(request).userID();
        HttpSession session = request.getSession(false);
        var data = service.prepareDocument(request.getParameter("document_type"),
                request.getParameter("purpose"), request.getParameter("purpose_other"), request.getMultiFileMap());
        try {
            session.setAttribute(DRAFT, new SessionDraft(owner, data, storage));
        } catch (RuntimeException e) {
            storage.deleteAll(data.files());
            throw e;
        }
        return Map.of("success", true, "documentType", data.documentType());
    }

    @GetMapping("/documents/draft")
    public Map<String, Object> draft(HttpServletRequest request) {
        long owner = requireProfile(request).userID();
        Object value = request.getSession(false).getAttribute(DRAFT);
        if (!(value instanceof SessionDraft draft) || draft.owner != owner)
            throw invalid();
        synchronized (draft) {
            if (draft.closed || draft.retained)
                throw invalid();
            return Map.of("documentType", draft.data.documentType());
        }
    }

    @PostMapping(value = "/documents", consumes = "application/json")
    public ResponseEntity<Map<String, Object>> document(@RequestBody RequestService.DocumentDetails body,
            HttpServletRequest request) {
        long owner = requireProfile(request).userID();
        HttpSession session = request.getSession(false);
        Object value = session.getAttribute(DRAFT);
        if (!(value instanceof SessionDraft draft) || draft.owner != owner)
            throw invalid();
        synchronized (draft) {
            if (draft.closed || draft.retained)
                throw invalid();
            long id = service.submitDocument(owner, draft.data, body);
            draft.retained = true;
            // A newer draft may have replaced this one. Do not remove it.
            try {
                if (session.getAttribute(DRAFT) == draft)
                    session.removeAttribute(DRAFT);
            } catch (IllegalStateException ignored) {
                /* Session ended after the successful commit. */ }
            return created(id);
        }
    }

    @PostMapping(value = "/reports", consumes = "multipart/form-data")
    public ResponseEntity<Map<String, Object>> report(MultipartHttpServletRequest request) {
        long owner = requireProfile(request).userID();
        if (request.getMultiFileMap().keySet().stream().anyMatch(k -> !k.equals("photos")))
            throw invalid();
        long id = service.submitReport(owner, request.getParameter("report_title"),
                request.getParameter("report_title_other"), request.getParameter("description"),
                request.getParameter("location"), request.getFiles("photos"));
        return created(id);
    }

    private static ResponseEntity<Map<String, Object>> created(long id) {
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true, "requestID", id));
    }

    private static ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "common.errors.generic");
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> error(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("error",
                e.getReason() == null ? "common.errors.generic" : e.getReason()));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, String>> tooLarge(MaxUploadSizeExceededException e) {
        return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE).body(Map.of("error", "common.errors.fileTooBig"));
    }
}
