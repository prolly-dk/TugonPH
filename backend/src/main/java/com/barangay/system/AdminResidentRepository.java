package com.barangay.system;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class AdminResidentRepository {

    private final JdbcTemplate jdbcTemplate;

    public AdminResidentRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public record ResidentData(
            String brngyID,
            String nameFirst,
            String nameMiddle,
            String nameLast,
            String address) {
    }

    private final RowMapper<ResidentData> rowMapper = (rs, rowNum) -> new ResidentData(
            rs.getString("brngyID"),
            rs.getString("nameFirst"),
            rs.getString("nameMiddle"),
            rs.getString("nameLast"),
            rs.getString("address"));

    // CREATE
    public void save(ResidentData resident) {

        String sql = """
                INSERT INTO residents (
                    brngyID, nameFirst, nameMiddle,
                    nameLast, address
                )
                VALUES (?, ?, ?, ?, ?)
                """;

        jdbcTemplate.update(
                sql,
                resident.brngyID(),
                resident.nameFirst(),
                resident.nameMiddle(),
                resident.nameLast(),
                resident.address());
    }

    // READ ALL
    public List<ResidentData> findAll(int limit, int offset) {

        String sql = """
                SELECT brngyID, nameFirst, nameMiddle,
                       nameLast, address
                FROM residents
                ORDER BY brngyID
                LIMIT ? OFFSET ?
                """;

        return jdbcTemplate.query(
                sql, rowMapper, limit, offset);
    }

    // READ BY BARANGAY ID
    public Optional<ResidentData> findByID(String id) {

        String sql = """
                SELECT brngyID, nameFirst, nameMiddle,
                       nameLast, address
                FROM residents
                WHERE brngyID = ?
                """;

        return jdbcTemplate.query(sql, rowMapper, id)
                .stream()
                .findFirst();
    }

    // UPDATE
    public boolean update(ResidentData resident) {

        String sql = """
                UPDATE residents
                SET nameFirst = ?,
                    nameMiddle = ?,
                    nameLast = ?,
                    address = ?
                WHERE brngyID = ?
                AND NOT EXISTS (
                    SELECT 1 FROM users
                    WHERE users.brngyID = residents.brngyID
                )
                """;

        return jdbcTemplate.update(
                sql,
                resident.nameFirst(),
                resident.nameMiddle(),
                resident.nameLast(),
                resident.address(),
                resident.brngyID()) > 0;
    }

    // DELETE
    public boolean delete(String id) {

        String sql = """
                DELETE FROM residents
                WHERE brngyID = ?
                AND NOT EXISTS (
                    SELECT 1 FROM users
                    WHERE users.brngyID = residents.brngyID
                )
                """;

        return jdbcTemplate.update(sql, id) > 0;
    }
}