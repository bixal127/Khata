package com.khata;

import com.khata.config.AppConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/** The app starts, the tables exist, and the database itself refuses bad entries. */
@IntegrationTest
@Transactional // every test is rolled back, so nothing stays in the test database
class SetupTest {

    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;

    long shopId;
    long customerId;

    @BeforeEach
    void addShopAndCustomer() {
        jdbc.update("INSERT INTO shops (shop_name, owner_name, email, password_hash, created_at) "
                + "VALUES ('Setup Shop', 'Owner', 'setup@test.local', 'x', CURRENT_TIMESTAMP)");
        shopId = jdbc.queryForObject("SELECT id FROM shops WHERE email = 'setup@test.local'", Long.class);
        jdbc.update("INSERT INTO customers (shop_id, name, created_at) VALUES (?, 'सीता शर्मा', CURRENT_TIMESTAMP)", shopId);
        customerId = jdbc.queryForObject("SELECT id FROM customers WHERE shop_id = ?", Long.class, shopId);
    }

    @Test
    void landingPageOpens() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).build();
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(view().name("landing"));
    }

    @Test
    void todayIsTheDateInNepal() {
        Clock clock = new AppConfig().clock(); // the real one, not the fixed clock of the tests
        assertThat(clock.getZone()).isEqualTo(ZoneId.of("Asia/Kathmandu"));

        // 18:20 UTC on 30 December is already 00:05 on 31 December in Nepal
        Clock justAfterMidnight = Clock.fixed(Instant.parse("2026-12-30T18:20:00Z"), clock.getZone());
        assertThat(LocalDate.now(justAfterMidnight)).isEqualTo(LocalDate.of(2026, 12, 31));
    }

    @Test
    void nepaliNamesAreStoredCorrectly() {
        String name = jdbc.queryForObject("SELECT name FROM customers WHERE id = ?", String.class, customerId);
        assertThat(name).isEqualTo("सीता शर्मा");
    }

    @Test
    void databaseRefusesAZeroAmount() {
        // Older MariaDB reports a failed CHECK with a general error code, so only the constraint name is checked
        assertThatThrownBy(() -> addEntry("CREDIT", "0.00", "key-1"))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("ck_entries_amount");
    }

    @Test
    void databaseRefusesAnUnknownType() {
        assertThatThrownBy(() -> addEntry("GIFT", "10.00", "key-1"))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("ck_entries_type");
    }

    @Test
    void databaseRefusesTheSameRequestKeyTwice() {
        addEntry("CREDIT", "10.00", "key-1");
        assertThatThrownBy(() -> addEntry("CREDIT", "10.00", "key-1"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private void addEntry(String type, String amount, String requestKey) {
        jdbc.update("INSERT INTO entries (shop_id, customer_id, type, amount, entry_date, request_key, created_at) "
                        + "VALUES (?, ?, ?, " + amount + ", CURRENT_DATE, ?, CURRENT_TIMESTAMP)",
                shopId, customerId, type, requestKey);
    }
}
