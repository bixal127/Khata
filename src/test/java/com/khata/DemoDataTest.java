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
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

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
        seeder = new DemoDataSeeder(demo, shopService, customerService, entryService, transaction);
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
}
