package com.barangay.system;

import java.util.List;
import java.time.LocalDate;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class NewsRepository {

    private final JdbcTemplate jdbcTemplate;

    public NewsRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private final RowMapper<News> rowMapper = (rs, rowNum) ->
        new News(
            rs.getLong("newsID"),
            rs.getString("headline"),
            rs.getString("summary"),
            rs.getString("body"),
            rs.getString("imageUrl"),
            rs.getString("imageAlt"),
            rs.getObject("datePublished", LocalDate.class)
        );

    public List<News> findAll() {

        String sql = """
            SELECT newsID, headline, summary, body,
                   imageUrl, imageAlt, datePublished
            FROM news
            ORDER BY datePublished DESC, newsID DESC
            """;

        return jdbcTemplate.query(sql, rowMapper);
    }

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
}