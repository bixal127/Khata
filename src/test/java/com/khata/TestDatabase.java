package com.khata;

import org.springframework.jdbc.core.JdbcTemplate;

/** Empties khata_test before a test. Rows that point at other rows are deleted first. */
public class TestDatabase {

    public static void clear(JdbcTemplate jdbc) {
        jdbc.update("DELETE FROM entries WHERE reversal_of IS NOT NULL");
        jdbc.update("DELETE FROM entries");
        jdbc.update("DELETE FROM customers");
        jdbc.update("DELETE FROM shops");
    }
}
