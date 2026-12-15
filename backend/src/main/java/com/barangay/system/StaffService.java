package com.barangay.system;

import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
public class StaffService {
    private final JdbcTemplate jdbc;
    private final ServiceRequestRepository requests;
    private final DocumentRequestRepository documents;
    private final ReportRepository reports;

    public StaffService(JdbcTemplate jdbc, ServiceRequestRepository requests,
            DocumentRequestRepository documents, ReportRepository reports) {
        this.jdbc = jdbc;
        this.requests = requests;
        this.documents = documents;
        this.reports = reports;
    }

    // Recheck the current database role instead of trusting a browser-supplied
    // role.
    public String currentRole(long userID) {
        return jdbc.query("SELECT authority FROM users WHERE userID = ?",
                (rs, n) -> rs.getString(1), userID).stream().findFirst()
                .orElseThrow(() -> error(HttpStatus.UNAUTHORIZED));
    }

    public boolean isStaff(String role) {
        return "staff".equals(role) || "admin".equals(role);
    }

    private void requireStaff(long userID) {
        if (!isStaff(currentRole(userID)))
            throw error(HttpStatus.FORBIDDEN);
    }

    public record Sender(Long userID, String brngyID, String name,
            String nameFirst, String nameMiddle, String nameLast) {
    }

    private static String fullName(String first, String middle, String last) {
        return (first + " " + (middle == null ? "" : middle) + " " + last)
                .trim().replaceAll("\\s+", " ");
    }

    public List<Map<String, Object>> list(long actorID) {
        requireStaff(actorID);
        return jdbc.query("""
                SELECT r.requestid, r.userid, r.servicetype, r.serviceitem,
                       r.datefiled, r.status, r.rejectReason,
                       u.nameFirst, u.nameMiddle, u.nameLast
                FROM user_service_requests r JOIN users u ON u.userID = r.userid
                ORDER BY r.datefiled DESC, r.requestid DESC
                """, (rs, n) -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("requestID", rs.getLong("requestid"));
            row.put("userID", rs.getLong("userid"));
            row.put("serviceType", rs.getString("servicetype"));
            row.put("serviceItem", rs.getString("serviceitem"));
            row.put("dateFiled", rs.getObject("datefiled", java.time.LocalDate.class));
            row.put("status", rs.getString("status"));
            row.put("rejectReason", rs.getString("rejectReason"));
            row.put("senderName",
                    fullName(rs.getString("nameFirst"), rs.getString("nameMiddle"), rs.getString("nameLast")));
            return row;
        });
    }

    private ServiceRequest find(long id) {
        return requests.findByRequestID(id).orElseThrow(() -> error(HttpStatus.NOT_FOUND));
    }

    public Map<String, Object> detail(long actorID, long id) {
        requireStaff(actorID);
        ServiceRequest parent = find(id);
        Sender sender = jdbc.query("""
                SELECT userID, brngyID, nameFirst, nameMiddle, nameLast FROM users WHERE userID = ?
                """, (rs, n) -> new Sender(rs.getLong("userID"), rs.getString("brngyID"),
                fullName(rs.getString("nameFirst"), rs.getString("nameMiddle"), rs.getString("nameLast")),
                rs.getString("nameFirst"), rs.getString("nameMiddle"), rs.getString("nameLast")),
                parent.getUserID()).stream().findFirst().orElseThrow(() -> error(HttpStatus.INTERNAL_SERVER_ERROR));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("request", parent);
        result.put("sender", sender);
        if ("report".equals(parent.getServiceType())) {
            result.put("report",
                    reports.findByRequestID(id).orElseThrow(() -> error(HttpStatus.INTERNAL_SERVER_ERROR)));
            result.put("photos", jdbc.query("""
                    SELECT photoID, fileName, mimeType, fileSize FROM report_photos WHERE requestID = ? ORDER BY photoID
                    """, (rs, n) -> Map.of("photoID", rs.getLong("photoID"), "fileName", rs.getString("fileName"),
                    "mimeType", rs.getString("mimeType"), "fileSize", rs.getLong("fileSize"),
                    "fileUrl", "/api/files/photos/" + rs.getLong("photoID")), id));
        } else if ("documentRequest".equals(parent.getServiceType())) {
            result.put("document",
                    documents.findByRequestID(id).orElseThrow(() -> error(HttpStatus.INTERNAL_SERVER_ERROR)));
            result.put("files",
                    jdbc.query(
                            """
                                    SELECT fileID, fileType, fileName, mimeType, fileSize FROM request_files WHERE requestID = ? ORDER BY fileID
                                    """,
                            (rs, n) -> Map.of("fileID", rs.getLong("fileID"), "field", rs.getString("fileType"),
                                    "fileName", rs.getString("fileName"), "mimeType", rs.getString("mimeType"),
                                    "fileSize", rs.getLong("fileSize"),
                                    "fileUrl", "/api/files/documents/" + rs.getLong("fileID")),
                            id));
        } else
            throw error(HttpStatus.INTERNAL_SERVER_ERROR);
        return result;
    }

    @Transactional
    public void updateStatus(long actorID, long id,
            String status, String reason) {
        ServiceRequest parent = find(id);
        if (status == null)
            throw error(HttpStatus.BAD_REQUEST);
        String expected = parent.getStatus();
        boolean allowed = switch (expected) {

            case "pending" ->
                Set.of("viewed", "rejected").contains(status);

            case "viewed" ->
                Set.of("inProcess", "rejected").contains(status);

            case "inProcess" ->
                "rejected".equals(status)
                        || ("report".equals(parent.getServiceType())
                                && "resolved".equals(status))
                        || ("documentRequest".equals(parent.getServiceType())
                                && "readyForPickup".equals(status));

            case "readyForPickup" ->
                "documentRequest".equals(parent.getServiceType())
                        && "finished".equals(status);

            default -> false;
        };
        if (!allowed)
            throw error(HttpStatus.BAD_REQUEST);
        String rejectReason = null;
        if ("rejected".equals(status)) {
            rejectReason = reason == null ? "" : reason.trim();
            if (rejectReason.isEmpty() || rejectReason.length() > 500)
                throw error(HttpStatus.BAD_REQUEST);
        }
        // Compare old status in the UPDATE so simultaneous staff changes cannot skip a
        // stage.
        int changed = jdbc.update("""
                UPDATE user_service_requests SET status = ?, rejectReason = ?
                WHERE requestid = ? AND status = ?
                AND EXISTS (SELECT 1 FROM users WHERE userID = ? AND authority IN ('staff', 'admin'))
                """, status, rejectReason, id, expected, actorID);
        if (changed != 1)
            throw error(HttpStatus.CONFLICT);

        jdbc.update("""
                INSERT INTO notifications (
                    userID,
                    requestID,
                    notificationType
                )
                VALUES (?, ?, ?)
                """,
                parent.getUserID(),
                id,
                status);
    }

    static ResponseStatusException error(HttpStatus status) {
        return new ResponseStatusException(status, "common.errors.generic");
    }
}
