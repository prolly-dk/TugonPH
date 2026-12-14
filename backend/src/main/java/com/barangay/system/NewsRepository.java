package com.barangay.system;

import java.util.List;
import java.util.Optional;
import java.time.LocalDate;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Date;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class NewsRepository {

    private final JdbcTemplate jdbcTemplate;

    public NewsRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private final RowMapper<News> rowMapper = (rs, rowNum) -> new News(
            rs.getLong("newsID"),
            rs.getString("headline"),
            rs.getString("summary"),
            rs.getString("body"),
            rs.getString("imageUrl"),
            rs.getString("imageAlt"),
            rs.getObject("datePublished", LocalDate.class));

    // READ ALL
    public List<News> findAll() {

        String sql = """
                SELECT newsID, headline, summary, body,
                       imageUrl, imageAlt, datePublished
                FROM news
                ORDER BY datePublished DESC, newsID DESC
                """;

        return jdbcTemplate.query(sql, rowMapper);
    }

    // READ LATEST
    public List<News> findLatest() {

        String sql = """
                SELECT newsID, headline, summary, body,
                       imageUrl, imageAlt, datePublished
                FROM news
                ORDER BY datePublished DESC, newsID DESC
                LIMIT 3
                """;

        return jdbcTemplate.query(sql, rowMapper);
    }

    // READ BY ID
    public Optional<News> findByID(long newsID) {

        String sql = """
                SELECT newsID, headline, summary, body,
                       imageUrl, imageAlt, datePublished
                FROM news
                WHERE newsID = ?
                """;

        return jdbcTemplate.query(sql, rowMapper, newsID)
                .stream()
                .findFirst();
    }

    // CREATE
    @Transactional
    public long save(News news, long postedBy) {

        String sql = """
                INSERT INTO news (
                    headline, summary, body,
                    imageUrl, imageAlt,
                    datePublished, postedBy
                )
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;

        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbcTemplate.update(connection -> {

            PreparedStatement ps = connection.prepareStatement(
                    sql, Statement.RETURN_GENERATED_KEYS);

            ps.setString(1, news.headline());
            ps.setString(2, news.summary());
            ps.setString(3, news.body());
            ps.setString(4, news.imageUrl());
            ps.setString(5, news.imageAlt());
            ps.setDate(6, Date.valueOf(news.datePublished()));
            ps.setLong(7, postedBy);

            return ps;

        }, keyHolder);

        Number key = keyHolder.getKey();

        if (key == null) {
            throw new IllegalStateException(
                    "Failed to generate news ID");
        }

        return key.longValue();
    }

    // UPDATE
    public boolean update(long newsID, News news) {

        String sql = """
                UPDATE news
                SET headline = ?,
                    summary = ?,
                    body = ?,
                    imageUrl = ?,
                    imageAlt = ?,
                    datePublished = ?
                WHERE newsID = ?
                """;

        int rows = jdbcTemplate.update(
                sql,
                news.headline(),
                news.summary(),
                news.body(),
                news.imageUrl(),
                news.imageAlt(),
                Date.valueOf(news.datePublished()),
                newsID);

        return rows > 0;
    }

    // DELETE
    public boolean delete(long newsID) {

        String sql = """
                DELETE FROM news
                WHERE newsID = ?
                """;

        return jdbcTemplate.update(sql, newsID) > 0;
    }
}