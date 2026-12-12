package com.barangay.system;

import org.springframework.stereotype.Repository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper; 
import java.util.List;
import java.util.Optional;

@Repository
public class ResidentRepository {
    private final JdbcTemplate jdbcTemplate;

    public ResidentRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private final RowMapper<Resident> residentRowMapper =
    (rs, rowNum) -> {
        Resident resident = new Resident();

        resident.setBrngyID(rs.getString("brngyID"));
        resident.setNameFirst(rs.getString("nameFirst"));
        resident.setNameMiddle(rs.getString("nameMiddle"));
        resident.setNameLast(rs.getString("nameLast"));
        resident.setAddress(rs.getString("address"));

        return resident;
    };

    public Optional<Resident> findByBarangayId(String brngyID) {

        String sql = "SELECT brngyID, nameFirst, nameMiddle, nameLast, address FROM residents WHERE brngyID = ?";

        List<Resident> residents = jdbcTemplate.query(
        sql, residentRowMapper, brngyID
        );

        if (residents.isEmpty()) {
        return Optional.empty();
        }

        return Optional.of(residents.get(0));

    }
}
