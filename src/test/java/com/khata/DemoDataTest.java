package com.khata;

import com.khata.config.DemoAccount;
import com.khata.config.DemoDataSeeder;
import com.khata.dto.CustomerRow;
import com.khata.dto.Dashboard;
import com.khata.service.CustomerService;
import com.khata.service.DashboardService;
import com.khata.service.EntryService;
import com.khata.service.ShopService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.authentication.event.InteractiveAuthenticationSuccessEvent;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The demo is off in tests (see @IntegrationTest), so the seeder is created and started by hand. */
@IntegrationTest
class DemoDataTest {

    @Autowired WebApplicationContext context;
    @Autowired DemoAccount demo;
    @Autowired ShopService shopService;
    @Autowired CustomerService customerService;
    @Autowired EntryService entryService;
    @Autowired DashboardService dashboardService;
    @Autowired TransactionTemplate transaction;
    @Autowired JdbcTemplate jdbc;

    DemoDataSeeder seeder;

    @BeforeEach
    void emptyDatabase() {
        TestDatabase.clear(jdbc);
        seeder = new DemoDataSeeder(demo, shopService, customerService, entryService, transaction, jdbc);
    }

    @Test
    void theDemoShopHasSomethingToShowOnEveryPage() throws Exception {
        seeder.run(null);

        new Browser(context).logIn(demo.getEmail(), demo.getPassword()).andExpect(redirectedUrl("/dashboard"));
        Long shopId = shopService.findByEmail(demo.getEmail()).orElseThrow().getId();
        Dashboard dashboard = dashboardService.load(shopId);
        assertThat(dashboard.owingMost()).hasSize(5);
        assertThat(dashboard.collectedToday()).isEqualByComparingTo("26950");
        assertThat(customerService.search(shopId, "", 0).getContent())
                .hasSize(10)
                .extracting(CustomerRow::balance)
                .anyMatch(balance -> balance.signum() < 0)   // an advance
                .anyMatch(balance -> balance.signum() == 0); // nothing owed
    }

    @Test
    void startingAgainAddsNothing() {
        seeder.run(null);
        Integer entries = jdbc.queryForObject("SELECT COUNT(*) FROM entries", Integer.class);

        seeder.run(null);

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM shops", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM entries", Integer.class)).isEqualTo(entries);
    }

    @Test
    void theFirstDemoLoginOfADayResetsOnlyTheDemoShop() throws Exception {
        seeder.run(null);
        Long demoShop = shopService.findByEmail(demo.getEmail()).orElseThrow().getId();
        Browser visitor = new Browser(context);
        visitor.logIn(demo.getEmail(), demo.getPassword());
        visitor.submit("/customers/new", "/customers", "name", "Added by a visitor");
        new Browser(context).signUpAndLogIn("real@example.com");
        Long realShop = shopService.findByEmail("real@example.com").orElseThrow().getId();
        jdbc.update("INSERT INTO customers (shop_id, name, created_at) VALUES (?, 'Real customer', ?)",
                realShop, LocalDateTime.now());
        // One minute before midnight in Nepal: the last moment of yesterday
        jdbc.update("UPDATE customers SET created_at = ?", TestClock.TODAY.atStartOfDay().minusMinutes(1));

        logInEvent("real@example.com");
        assertThat(customersOf(demoShop)).isEqualTo(11); // another shop's login changes nothing

        // Several visitors at the same moment: it is reset once, not mixed up or doubled
        IntStream.range(0, 5).parallel().forEach(i -> logInEvent(demo.getEmail()));

        assertThat(customersOf(demoShop)).isEqualTo(10);
        assertThat(dashboardService.load(demoShop).collectedToday()).isEqualByComparingTo("26950");
        assertThat(customersOf(realShop)).isEqualTo(1);
        visitor.open("/dashboard").andExpect(status().isOk()); // still logged in
    }

    @Test
    void aLaterLoginOnTheSameDayKeepsWhatVisitorsAdded() throws Exception {
        seeder.run(null);
        Long demoShop = shopService.findByEmail(demo.getEmail()).orElseThrow().getId();
        Browser visitor = new Browser(context);
        visitor.logIn(demo.getEmail(), demo.getPassword());
        visitor.submit("/customers/new", "/customers", "name", "Added by a visitor");

        logInEvent(demo.getEmail());

        assertThat(customersOf(demoShop)).isEqualTo(11);
    }

    private void logInEvent(String email) {
        seeder.afterLogin(new InteractiveAuthenticationSuccessEvent(
                new TestingAuthenticationToken(email, null), getClass()));
    }

    private Integer customersOf(Long shopId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM customers WHERE shop_id = ?", Integer.class, shopId);
    }
}
