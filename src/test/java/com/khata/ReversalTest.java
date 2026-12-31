package com.khata;

import com.khata.domain.Entry;
import com.khata.domain.EntryType;
import com.khata.dto.EntryForm;
import com.khata.dto.HistoryRow;
import com.khata.exception.CannotReverseException;
import com.khata.repository.EntryRepository;
import com.khata.service.EntryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static com.khata.TestClock.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class ReversalTest {

    static final LocalDate LAST_WEEK = TODAY.minusDays(7);

    @Autowired WebApplicationContext context;
    @Autowired EntryRepository entries;
    @Autowired EntryService entryService;
    @Autowired JdbcTemplate jdbc;

    Browser shop;
    String page;
    Long customerId;
    Long shopId;

    @BeforeEach
    void oneShopWithOneCustomer() throws Exception {
        TestDatabase.clear(jdbc);
        shop = new Browser(context);
        shop.signUpAndLogIn("a@example.com");
        page = shop.submit("/customers/new", "/customers", "name", "Sita")
                .andReturn().getResponse().getRedirectedUrl();
        customerId = Long.valueOf(page.substring("/customers/".length()));
        shopId = jdbc.queryForObject("SELECT shop_id FROM customers WHERE id = ?", Long.class, customerId);
    }

    @Test
    void aReversalIsANewOppositeEntryAndTheOriginalStaysTheSame() throws Exception {
        Entry wrong = record(EntryType.CREDIT, "500.50", LAST_WEEK);
        Map<String, Object> before = jdbc.queryForMap("SELECT * FROM entries WHERE id = ?", wrong.getId());

        reverse(shop, wrong).andExpect(redirectedUrl(page));

        assertThat(jdbc.queryForMap("SELECT * FROM entries WHERE id = ?", wrong.getId())).isEqualTo(before);
        HistoryRow reversal = entryService.history(shopId, customerId).getFirst();
        assertThat(reversal.type()).isEqualTo(EntryType.PAYMENT);
        assertThat(reversal.amount()).isEqualByComparingTo("500.50");
        assertThat(reversal.reversalOf()).isEqualTo(wrong.getId());
        assertThat(reversal.date()).isEqualTo(TODAY); // the day of the correction, not of the mistake
        assertThat(reversal.balance()).isEqualByComparingTo("0");
        shop.open(page)
                .andExpect(content().string(containsString("Reversed: Udhaar given Rs. 500.50")))
                .andExpect(content().string(containsString("Udhaar reversed")))
                .andExpect(content().string(not(containsString("/reverse\"")))); // no button left to press
    }

    @Test
    void theBalanceIsRightWithCreditsPaymentsReversalsAndAnAdvance() {
        record(EntryType.CREDIT, "1000", LAST_WEEK);
        Entry wrongCredit = record(EntryType.CREDIT, "300", LAST_WEEK);
        record(EntryType.PAYMENT, "400.25", TODAY);
        assertThat(balance()).isEqualByComparingTo("899.75");

        entryService.reverse(shopId, wrongCredit.getId());
        assertThat(balance()).isEqualByComparingTo("599.75");

        Entry wrongPayment = record(EntryType.PAYMENT, "799.75", TODAY);
        assertThat(balance()).isEqualByComparingTo("-200"); // an advance

        entryService.reverse(shopId, wrongPayment.getId());
        assertThat(balance()).isEqualByComparingTo("599.75");
        assertThat(entryService.history(shopId, customerId).getFirst().balance()).isEqualByComparingTo("599.75");
    }

    @Test
    void anEntryCannotBeReversedTwice() throws Exception {
        Entry wrong = record(EntryType.CREDIT, "500", TODAY);
        reverse(shop, wrong);

        reverse(shop, wrong).andExpect(redirectedUrl(page));

        shop.open(page).andExpect(content().string(containsString("This entry was already reversed")));
        assertThat(entries.count()).isEqualTo(2);
        assertThat(balance()).isEqualByComparingTo("0");
    }

    @Test
    void reversingManyTimesAtOnceSavesOneReversal() throws Exception {
        Entry wrong = record(EntryType.CREDIT, "500", TODAY);
        Callable<Entry> reverse = () -> entryService.reverse(shopId, wrong.getId());

        int refused = 0;
        try (ExecutorService threads = Executors.newFixedThreadPool(5)) {
            for (Future<Entry> result : threads.invokeAll(List.of(reverse, reverse, reverse, reverse, reverse))) {
                try {
                    result.get();
                } catch (ExecutionException ex) {
                    assertThat(ex.getCause()).isInstanceOf(CannotReverseException.class);
                    refused++;
                }
            }
        }
        assertThat(refused).isEqualTo(4);
        assertThat(entries.count()).isEqualTo(2);
    }

    @Test
    void aReversalCannotBeReversed() {
        Entry wrong = record(EntryType.PAYMENT, "500", TODAY);
        Entry reversal = entryService.reverse(shopId, wrong.getId());

        assertThatThrownBy(() -> entryService.reverse(shopId, reversal.getId()))
                .isInstanceOf(CannotReverseException.class)
                .hasMessageContaining("A reversal cannot be reversed");
        assertThat(entries.count()).isEqualTo(2);
    }

    @Test
    void anotherShopCannotReverseAnEntry() throws Exception {
        Entry entry = record(EntryType.CREDIT, "500", TODAY);
        Browser other = new Browser(context);
        other.signUpAndLogIn("b@example.com");

        other.submit("/customers/new", "/entries/" + entry.getId() + "/reverse").andExpect(status().isNotFound());
        assertThat(entries.count()).isEqualTo(1);
    }

    private Entry record(EntryType type, String amount, LocalDate date) {
        EntryForm form = new EntryForm(date);
        form.setType(type);
        form.setAmount(new BigDecimal(amount));
        return entryService.record(shopId, customerId, form).entry();
    }

    private ResultActions reverse(Browser browser, Entry entry) throws Exception {
        return browser.submit(page, "/entries/" + entry.getId() + "/reverse");
    }

    private BigDecimal balance() {
        return entryService.balance(shopId, customerId);
    }
}
