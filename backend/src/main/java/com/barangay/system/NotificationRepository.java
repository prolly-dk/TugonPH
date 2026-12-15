package com.barangay.system;

import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class NotificationRepository {

    private final JdbcTemplate jdbc;

    public NotificationRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record NotificationData(
        long notificationID,
        long requestID,
        String notificationType,
        String serviceType,
        String serviceItem,
        String createdAt
    ) {}

    public List<NotificationData> findByUserID(long userID) {

        return jdbc.query("""
            SELECT n.notificationID,
                   n.requestID,
                   n.notificationType,
                   n.createdAt,
                   r.servicetype,
                   r.serviceitem
            FROM notifications n
            JOIN user_service_requests r
                ON n.requestID = r.requestid
            WHERE n.userID = ?
            ORDER BY n.createdAt DESC,
                     n.notificationID DESC
            LIMIT 50
            """,
            (rs, rowNum) -> new NotificationData(
                rs.getLong("notificationID"),
                rs.getLong("requestID"),
                rs.getString("notificationType"),
                rs.getString("servicetype"),
                rs.getString("serviceitem"),
                rs.getTimestamp("createdAt")
                    .toInstant().toString()
            ),
            userID
        );
    }
}