package com.barangay.system;

import org.springframework.stereotype.Repository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class DocumentRequestRepository {

    private final JdbcTemplate jdbcTemplate;

    public DocumentRequestRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private final RowMapper<DocumentRequest> documentRowMapper = (rs, rowNum) -> new DocumentRequest(
            rs.getLong("requestID"),
            rs.getString("documentType"),
            rs.getString("purpose"),
            rs.getString("purposeOther"),
            rs.getString("nameFirst"),
            rs.getString("nameMiddle"),
            rs.getString("nameLast"),
            rs.getString("address"),
            rs.getInt("age"),
            rs.getString("sex"),
            rs.getObject("birthDate", LocalDate.class));

    // Save document request details
    public void save(DocumentRequest document) {

        String sql = """
                INSERT INTO document_requests (
                    requestID,
                    documentType,
                    purpose,
                    purposeOther,
                    nameFirst,
                    nameMiddle,
                    nameLast,
                    address,
                    age,
                    sex,
                    birthDate
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        int rowsAffected = jdbcTemplate.update(
                sql,
                document.requestID(),
                document.documentType(),
                document.purpose(),
                document.purposeOther(),
                document.nameFirst(),
                document.nameMiddle(),
                document.nameLast(),
                document.address(),
                document.age(),
                document.sex(),
                document.birthDate());

        if (rowsAffected != 1) {
            throw new IllegalStateException(
                    "Failed to save document request");
        }
    }

    // Retrieve document request details
    public Optional<DocumentRequest> findByRequestID(
            Long requestID) {

        String sql = """
                SELECT *
                FROM document_requests
                WHERE requestID = ?
                """;

        List<DocumentRequest> documents = jdbcTemplate.query(
                sql,
                documentRowMapper,
                requestID);

        if (documents.isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(documents.get(0));
    }
}