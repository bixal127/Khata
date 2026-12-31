package com.khata;

import com.khata.domain.EntryType;
import com.khata.dto.EntryForm;
import com.khata.service.EntryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;

import static com.khata.TestClock.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class ShareTest {

    @Autowired WebApplicationContext context;
    @Autowired EntryService entryService;
    @Autowired JdbcTemplate jdbc;

    Browser shop;
    Browser visitor; // never logs in
    String page;
    Long customerId;

    @BeforeEach
    void oneShopWithOneCustomer() throws Exception {
        TestDatabase.clear(jdbc);
        shop = new Browser(context);
        shop.signUpAndLogIn("a@example.com");
        visitor = new Browser(context);
        page = shop.submit("/customers/new", "/customers",
                        "name", "Sita Sharma", "phone", "9841234567", "address", "Suryabinayak")
                .andReturn().getResponse().getRedirectedUrl();
        customerId = Long.valueOf(page.substring("/customers/".length()));
    }

    @Test
    void theLinkIsOffUntilTheShopTurnsItOn() throws Exception {
        assertThat(token()).isNull();

        String token = turnOn();

        assertThat(token).matches("[A-Za-z0-9_-]{43}"); // 32 bytes
        shop.open(page).andExpect(content().string(containsString("http://localhost/k/" + token)));
    }

    @Test
    void theVisitorSeesTheBalanceAndHistoryButNoPrivateDetails() throws Exception {
        Long shopId = jdbc.queryForObject("SELECT shop_id FROM customers WHERE id = ?", Long.class, customerId);
        EntryForm form = new EntryForm(TODAY);
        form.setType(EntryType.CREDIT);
        form.setAmount(new BigDecimal("1250"));
        form.setNote("Rice");
        entryService.record(shopId, customerId, form);

        visitor.open("/k/" + turnOn())
                .andExpect(status().isOk())
                .andExpect(header().string("X-Robots-Tag", "noindex"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(content().string(containsString("Shop of a@example.com")))
                .andExpect(content().string(containsString("Sita Sharma")))
                .andExpect(content().string(containsString("Owes <strong>Rs. 1,250.00</strong>")))
                .andExpect(content().string(containsString("Rice")))
                .andExpect(content().string(not(containsString("9841234567"))))
                .andExpect(content().string(not(containsString("Suryabinayak"))))
                .andExpect(content().string(not(containsString("<form")))); // read only
        visitor.open(page).andExpect(redirectedUrl("/login")); // the link opens nothing else
    }

    @Test
    void aReplacedLinkStopsWorking() throws Exception {
        String oldToken = turnOn();
        String newToken = turnOn();

        assertThat(newToken).isNotEqualTo(oldToken);
        visitor.open("/k/" + oldToken).andExpect(status().isNotFound());
        visitor.open("/k/" + newToken).andExpect(status().isOk());
    }

    @Test
    void aTurnedOffLinkStopsWorking() throws Exception {
        String token = turnOn();

        shop.submit(page, page + "/share/off").andExpect(redirectedUrl(page));

        assertThat(token()).isNull();
        visitor.open("/k/" + token).andExpect(status().isNotFound());
    }

    @Test
    void aWrongLinkIsNotFound() throws Exception {
        turnOn();
        jdbc.update("UPDATE customers SET share_token = 'AbCdEf' WHERE id = ?", customerId);

        visitor.open("/k/AbCdEf").andExpect(status().isOk());
        for (String wrong : new String[]{"abcdef", "AbCdE", "AbCdEfG", "null", "सीता"}) {
            visitor.open("/k/" + wrong).andExpect(status().isNotFound());
        }
    }

    @Test
    void anotherShopCannotChangeTheLink() throws Exception {
        String token = turnOn();
        Browser other = new Browser(context);
        other.signUpAndLogIn("b@example.com");

        other.submit("/customers/new", page + "/share").andExpect(status().isNotFound());
        other.submit("/customers/new", page + "/share/off").andExpect(status().isNotFound());
        assertThat(token()).isEqualTo(token);
    }

    private String turnOn() throws Exception {
        shop.submit(page, page + "/share").andExpect(redirectedUrl(page));
        return token();
    }

    private String token() {
        return jdbc.queryForObject("SELECT share_token FROM customers WHERE id = ?", String.class, customerId);
    }
}
