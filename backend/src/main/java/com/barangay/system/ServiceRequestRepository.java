package com.barangay.system;

import org.springframework.stereotype.Repository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class ServiceRequestRepository {

    private final JdbcTemplate jdbcTemplate;

    public ServiceRequestRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private final RowMapper<ServiceRequest> requestRowMapper = (rs, rowNum) -> {

        ServiceRequest request = new ServiceRequest();

        request.setRequestID(rs.getLong("requestid"));
        request.setUserID(rs.getLong("userid"));
        request.setServiceType(rs.getString("servicetype"));
        request.setServiceItem(rs.getString("serviceitem"));
        request.setDateFiled(
                rs.getObject("datefiled", LocalDate.class));
        request.setStatus(rs.getString("status"));
        request.setRejectReason(rs.getString("rejectReason"));

        return request;
    };

    // Generate a unique request ID
    public long generateRequestID() {

        Long requestID = jdbcTemplate.queryForObject(
                "SELECT NEXTVAL(request_id_seq)",
                Long.class);

        if (requestID == null) {
            throw new IllegalStateException(
                    "Failed to generate request ID");
        }

        return requestID;
    }

    // Insert a new service request
    public void save(ServiceRequest request) {

        String sql = """
                INSERT INTO user_service_requests (
                    requestid,
                    userid,
                    servicetype,
                    serviceitem,
                    datefiled,
                    status
                )
                VALUES (?, ?, ?, ?, ?, 'pending')
                """;

        int rowsAffected = jdbcTemplate.update(
                sql,
                request.getRequestID(),
                request.getUserID(),
                request.getServiceType(),
                request.getServiceItem(),
                request.getDateFiled());

        if (rowsAffected != 1) {
            throw new IllegalStateException(
                    "Failed to save service request");
        }
    }

    // Retrieve requests belonging to a specific user
    public List<ServiceRequest> findByUserID(Long userID) {

        String sql = """
                SELECT *
                FROM user_service_requests
                WHERE userid = ?
                AND hiddenFromUser = FALSE
                ORDER BY datefiled DESC, requestid DESC
                """;

        return jdbcTemplate.query(
                sql, requestRowMapper, userID);
    }

    // Find a specific request
    public Optional<ServiceRequest> findByRequestID(Long requestID) {

        String sql = """
                SELECT *
                FROM user_service_requests
                WHERE requestid = ?
                """;

        List<ServiceRequest> requests = jdbcTemplate.query(
                sql, requestRowMapper, requestID);

        if (requests.isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(requests.get(0));
    }

    // Retrieve all requests for authorized staff
    public List<ServiceRequest> findAll() {

        String sql = """
                SELECT *
                FROM user_service_requests
                ORDER BY datefiled DESC, requestid DESC
                """;

        return jdbcTemplate.query(sql, requestRowMapper);
    }

    // Update a request status
    public boolean updateStatus(
            Long requestID,
            String status,
            String rejectReason) {

        String sql = """
                UPDATE user_service_requests
                SET status = ?, rejectReason = ?
                WHERE requestid = ?
                """;

        int rowsAffected = jdbcTemplate.update(
                sql, status, rejectReason, requestID);

        return rowsAffected == 1;
    }
}