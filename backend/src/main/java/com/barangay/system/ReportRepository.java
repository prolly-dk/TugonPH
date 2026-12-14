package com.barangay.system;

import org.springframework.stereotype.Repository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.List;
import java.util.Optional;

@Repository
public class ReportRepository {

    private final JdbcTemplate jdbcTemplate;

    public ReportRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private final RowMapper<Report> reportRowMapper = (rs, rowNum) -> new Report(
            rs.getLong("requestID"),
            rs.getString("reportTitle"),
            rs.getString("reportTitleOther"),
            rs.getString("description"),
            rs.getString("location"));

    // Save report details
    public void save(Report report) {

        String sql = """
                INSERT INTO reports (
                    requestID,
                    reportTitle,
                    reportTitleOther,
                    description,
                    location
                )
                VALUES (?, ?, ?, ?, ?)
                """;

        int rowsAffected = jdbcTemplate.update(
                sql,
                report.requestID(),
                report.reportTitle(),
                report.reportTitleOther(),
                report.description(),
                report.location());

        if (rowsAffected != 1) {
            throw new IllegalStateException(
                    "Failed to save report");
        }
    }

    // Retrieve report details
    public Optional<Report> findByRequestID(Long requestID) {

        String sql = """
                SELECT *
                FROM reports
                WHERE requestID = ?
                """;

        List<Report> reports = jdbcTemplate.query(
                sql,
                reportRowMapper,
                requestID);

        if (reports.isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(reports.get(0));
    }
}