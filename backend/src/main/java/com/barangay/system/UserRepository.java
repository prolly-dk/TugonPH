package com.barangay.system;

import org.springframework.stereotype.Repository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;

@Repository
public class UserRepository {

    private final JdbcTemplate jdbcTemplate;

    public UserRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private final RowMapper<User> userRowMapper = (rs, rowNum) -> {
        User user = new User();

        user.setUserID(rs.getLong("userID"));
        user.setAuthority(rs.getString("authority"));
        user.setBrngyID(rs.getString("brngyID"));
        user.setEmailAddress(rs.getString("emailAddress"));
        user.setPhoneNumber(rs.getString("phoneNumber"));
        user.setPassword(rs.getString("password"));
        user.setNameFirst(rs.getString("nameFirst"));
        user.setNameMiddle(rs.getString("nameMiddle"));
        user.setNameLast(rs.getString("nameLast"));
        user.setAddress(rs.getString("address"));

        return user;
    };

    // Find account by email address
    public Optional<User> findByEmailAddress(String emailAddress) {

        String sql = """
                SELECT userID, authority, brngyID, emailAddress,
                       phoneNumber, password, nameFirst,
                       nameMiddle, nameLast, address
                FROM users
                WHERE emailAddress = ?
                """;

        List<User> users = jdbcTemplate.query(
                sql, userRowMapper, emailAddress);

        if (users.isEmpty()) {
            return Optional.empty();
        }

        if (users.size() > 1) {
            throw new IllegalStateException(
                    "Duplicate user accounts found");
        }

        return Optional.of(users.get(0));
    }

    // Find account by phone number
    public Optional<User> findByPhoneNumber(String phoneNumber) {

        String sql = """
                SELECT userID, authority, brngyID, emailAddress,
                       phoneNumber, password, nameFirst,
                       nameMiddle, nameLast, address
                FROM users
                WHERE phoneNumber = ?
                """;

        List<User> users = jdbcTemplate.query(
                sql, userRowMapper, phoneNumber);

        if (users.isEmpty()) {
            return Optional.empty();
        }

        if (users.size() > 1) {
            throw new IllegalStateException(
                    "Duplicate user accounts found");
        }

        return Optional.of(users.get(0));
    }

    // Check if email is already registered
    public boolean existsByEmailAddress(String emailAddress) {

        String sql = """
                SELECT EXISTS(
                    SELECT 1 FROM users WHERE emailAddress = ?
                )
                """;

        Boolean exists = jdbcTemplate.queryForObject(
                sql, Boolean.class, emailAddress);

        return Boolean.TRUE.equals(exists);
    }

    // Check if phone number is already registered
    public boolean existsByPhoneNumber(String phoneNumber) {

        String sql = """
                SELECT EXISTS(
                    SELECT 1 FROM users WHERE phoneNumber = ?
                )
                """;

        Boolean exists = jdbcTemplate.queryForObject(
                sql, Boolean.class, phoneNumber);

        return Boolean.TRUE.equals(exists);
    }

    // Check if resident already has an account
    public boolean existsByBarangayId(String brngyID) {

        String sql = """
                SELECT EXISTS(
                    SELECT 1 FROM users WHERE brngyID = ?
                )
                """;

        Boolean exists = jdbcTemplate.queryForObject(
                sql, Boolean.class, brngyID);

        return Boolean.TRUE.equals(exists);
    }

    // Save a newly registered resident account
    // Password must already be hashed by AuthService
    public long save(User user) {

        String sql = """
                INSERT INTO users (
                    authority,
                    brngyID,
                    emailAddress,
                    phoneNumber,
                    password,
                    nameFirst,
                    nameMiddle,
                    nameLast,
                    address
                )
                VALUES ('user', ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        KeyHolder keyHolder = new GeneratedKeyHolder();

        int rowsAffected = jdbcTemplate.update(connection -> {

            PreparedStatement ps = connection.prepareStatement(
                    sql, Statement.RETURN_GENERATED_KEYS);

            ps.setString(1, user.getBrngyID());
            ps.setString(2, user.getEmailAddress());
            ps.setString(3, user.getPhoneNumber());
            ps.setString(4, user.getPassword());
            ps.setString(5, user.getNameFirst());
            ps.setString(6, user.getNameMiddle());
            ps.setString(7, user.getNameLast());
            ps.setString(8, user.getAddress());

            return ps;

        }, keyHolder);

        Number generatedID = keyHolder.getKey();

        if (rowsAffected != 1 || generatedID == null) {
            throw new IllegalStateException(
                    "Failed to save user account");
        }

        return generatedID.longValue();
    }
}