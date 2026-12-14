package com.barangay.system;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class RequestService {
    private final ServiceRequestRepository requests;
    private final DocumentRequestRepository documents;
    private final ReportRepository reports;
    private final FileStorageService storage;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;

    public RequestService(ServiceRequestRepository requests, DocumentRequestRepository documents,
            ReportRepository reports, FileStorageService storage, JdbcTemplate jdbc,
            TransactionTemplate transaction) {
        this.requests = requests;
        this.documents = documents;
        this.reports = reports;
        this.storage = storage;
        this.jdbc = jdbc;
        this.transaction = transaction;
    }

    private static final Map<String, String> DOCUMENT_NAMES = Map.of(
            "barangayCertificate", "Barangay Certificate",
            "certificateOfResidency", "Certificate of Residency",
            "certificateOfIndigency", "Certificate of Indigency",
            "firstTimeJobSeeker", "First-Time Job Seeker Certification",
            "communityTaxCertificate", "Community Tax Certificate (Cedula)");
    private static final Map<String, String> REPORT_NAMES = Map.of(
            "noiseComplaint", "Noise Complaint", "potholes", "Potholes",
            "brokenStreetlight", "Broken Streetlight", "mishandledTrash", "Mishandled Trash",
            "other", "Other");
    private static final Set<String> PURPOSES = Set.of(
            "medicalAssistance", "educationalAssistance", "financialAid", "burialAid", "other");

    public record DocumentDraft(String documentType, String purpose, String purposeOther,
            List<FileStorageService.StoredFile> files) {
    }

    public record DocumentDetails(String document_type, String first_name, String middle_name,
            String last_name, String address, Integer age, String sex,
            String birth_date) {
    }

    public List<ServiceRequest> findMine(long userID) {
        return requests.findByUserID(userID);
    }

    public Map<String, Object> findMyRequest(long userID, long requestID) {
        ServiceRequest parent = requests.findByRequestID(requestID)
                .filter(r -> Long.valueOf(userID).equals(r.getUserID()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "common.errors.generic"));
        if ("documentRequest".equals(parent.getServiceType())) {
            return Map.of("request", parent, "document", documents.findByRequestID(requestID).orElseThrow());
        }
        if ("report".equals(parent.getServiceType())) {
            return Map.of("request", parent, "report", reports.findByRequestID(requestID).orElseThrow());
        }
        throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "common.errors.generic");
    }

    // Step 1: validate required files and save them privately, but do not create a
    // ticket yet.
    public DocumentDraft prepareDocument(String type, String purpose, String purposeOther,
            Map<String, List<MultipartFile>> files) {
        type = required(type, 40);
        Set<String> requiredFields;
        Set<String> optionalFields;
        switch (type) {
            case "barangayCertificate", "certificateOfResidency" -> {
                requiredFields = Set.of("valid_id", "proof_of_residency");
                optionalFields = Set.of("cedula");
            }
            case "certificateOfIndigency" -> {
                requiredFields = Set.of("valid_id", "proof_of_residency");
                optionalFields = Set.of();
            }
            case "firstTimeJobSeeker" -> {
                requiredFields = Set.of("valid_id", "proof_of_education");
                optionalFields = Set.of("proof_of_residency");
            }
            case "communityTaxCertificate" -> {
                requiredFields = Set.of("valid_id");
                optionalFields = Set.of("proof_of_income");
            }
            default -> throw invalid();
        }
        if (type.equals("certificateOfIndigency")) {
            purpose = required(purpose, 40);
            if (!PURPOSES.contains(purpose))
                throw invalid();
            purposeOther = purpose.equals("other") ? required(purposeOther, 100) : null;
        } else {
            purpose = null;
            purposeOther = null;
        }
        for (String field : requiredFields) {
            if (nonEmpty(files.getOrDefault(field, List.of())).size() != 1)
                throw invalid();
        }
        List<FileStorageService.StoredFile> saved = new ArrayList<>();
        try {
            for (var entry : files.entrySet()) {
                String field = entry.getKey();
                List<MultipartFile> parts = nonEmpty(entry.getValue());
                if (!requiredFields.contains(field) && !optionalFields.contains(field)) {
                    if (!parts.isEmpty())
                        throw invalid();
                    continue;
                }
                if (parts.size() > 1)
                    throw invalid();
                for (MultipartFile part : parts)
                    saved.add(storage.store(field, part, false));
            }
            return new DocumentDraft(type, purpose, purposeOther, List.copyOf(saved));
        } catch (RuntimeException e) {
            storage.deleteAll(saved);
            throw e;
        }
    }

    // Step 2: atomically create parent, document details, and file metadata.
    public long submitDocument(long userID, DocumentDraft draft, DocumentDetails body) {
        if (draft == null || body == null || !draft.documentType().equals(body.document_type()))
            throw invalid();
        String first = required(body.first_name(), 100);
        String middle = optional(body.middle_name(), 100);
        String last = required(body.last_name(), 100);
        String address = required(body.address(), 255);
        String sex = required(body.sex(), 6);
        if (!Set.of("male", "female").contains(sex))
            throw invalid();
        if (body.age() == null || body.age() < 1 || body.age() > 120)
            throw invalid();
        LocalDate birth;
        try {
            birth = LocalDate.parse(body.birth_date());
        } catch (RuntimeException e) {
            throw invalid();
        }
        if (birth.isAfter(today()))
            throw invalid();
        Long id = transaction.execute(tx -> {
            long requestID = createParent(userID, "documentRequest", DOCUMENT_NAMES.get(draft.documentType()));
            documents.save(new DocumentRequest(requestID, draft.documentType(), draft.purpose(),
                    draft.purposeOther(), first, middle, last, address, body.age(), sex, birth));
            for (var file : draft.files()) {
                jdbc.update("""
                        INSERT INTO request_files (requestID, fileType, fileName, storagePath, mimeType, fileSize)
                        VALUES (?, ?, ?, ?, ?, ?)
                        """, requestID, file.field(), file.fileName(), file.storagePath(), file.mimeType(),
                        file.fileSize());
            }
            return requestID;
        });
        if (id == null)
            throw new IllegalStateException("Document transaction returned no ID");
        return id;
    }

    public long submitReport(long userID, String title, String other, String description,
            String location, List<MultipartFile> photos) {
        String category = required(title, 40);
        if (!REPORT_NAMES.containsKey(category))
            throw invalid();
        String otherTitle = category.equals("other") ? required(other, 100) : null;
        String item = otherTitle == null ? REPORT_NAMES.get(category) : otherTitle;
        String detail = required(description, 2000);
        String address = required(location, 255);
        List<MultipartFile> parts = nonEmpty(photos);
        if (parts.size() > 10)
            throw invalid(); // Proposed defense limit; coordinate with frontend.
        List<FileStorageService.StoredFile> saved = new ArrayList<>();
        try {
            for (MultipartFile part : parts)
                saved.add(storage.store("photos", part, true));
            Long id = transaction.execute(tx -> {
                long requestID = createParent(userID, "report", item);
                reports.save(new Report(requestID, category, otherTitle, detail, address));
                for (var file : saved) {
                    jdbc.update("""
                            INSERT INTO report_photos (requestID, fileName, storagePath, mimeType, fileSize)
                            VALUES (?, ?, ?, ?, ?)
                            """, requestID, file.fileName(), file.storagePath(), file.mimeType(), file.fileSize());
                }
                return requestID;
            });
            if (id == null)
                throw new IllegalStateException("Report transaction returned no ID");
            return id;
        } catch (RuntimeException e) {
            storage.deleteAll(saved);
            throw e;
        }
    }

    private long createParent(long userID, String type, String item) {
        long id = requests.generateRequestID();
        ServiceRequest request = new ServiceRequest();
        request.setRequestID(id);
        request.setUserID(userID);
        request.setServiceType(type);
        request.setServiceItem(item);
        request.setDateFiled(today());
        request.setStatus("pending");
        requests.save(request);
        return id;
    }

    private static LocalDate today() {
        return LocalDate.now(ZoneId.of("Asia/Manila"));
    }

    private static List<MultipartFile> nonEmpty(List<MultipartFile> files) {
        return files.stream().filter(f -> !f.isEmpty()).toList();
    }

    private static String optional(String value, int max) {
        String result = value == null ? "" : value.trim();
        if (result.length() > max)
            throw invalid();
        return result;
    }

    private static String required(String value, int max) {
        String result = optional(value, max);
        if (result.isEmpty())
            throw invalid();
        return result;
    }

    private static ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "common.errors.generic");
    }
}
