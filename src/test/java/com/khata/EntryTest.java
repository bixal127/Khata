package com.khata;

import com.khata.domain.EntryType;
import com.khata.dto.EntryForm;
import com.khata.dto.HistoryRow;
import com.khata.dto.RecordedEntry;
import com.khata.repository.EntryRepository;
import com.khata.service.EntryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static com.khata.TestClock.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class EntryTest {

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
    void anEntryIsSavedAsTyped() throws Exception {
        record("CREDIT", "1250.50", "2026-12-31", " चामल ").andExpect(redirectedUrl(page));

        // Read without Java's date types, to be sure the day did not move
        assertThat(jdbc.queryForObject("SELECT CAST(entry_date AS CHAR(10)) FROM entries", String.class))
                .isEqualTo("2026-12-31");
        HistoryRow row = entryService.history(shopId, customerId).getFirst();
        assertThat(row.type()).isEqualTo(EntryType.CREDIT);
        assertThat(row.amount()).isEqualByComparingTo("1250.50");
        assertThat(row.date()).isEqualTo(TODAY);
        assertThat(row.note()).isEqualTo("चामल");
        shop.open(page)
                .andExpect(content().string(containsString("Rs. 1,250.50")))
                .andExpect(content().string(containsString("31 Dec 2026")));
    }

    @Test
    void theBalanceIsCreditMinusPaymentAndCanBeAnAdvance() throws Exception {
        assertThat(entryService.balance(shopId, customerId)).isEqualByComparingTo("0");
        shop.open(page).andExpect(content().string(containsString("Nothing owed")));

        record("CREDIT", "500", "2026-12-31", "");
        record("PAYMENT", "200.25", "2026-12-31", "");
        assertThat(entryService.balance(shopId, customerId)).isEqualByComparingTo("299.75");

        record("PAYMENT", "499.75", "2026-12-31", "");
        assertThat(entryService.balance(shopId, customerId)).isEqualByComparingTo("-200");
        shop.open(page).andExpect(content().string(containsString("Advance <strong>Rs. 200.00</strong>")));
        shop.open("/customers").andExpect(content().string(containsString("Advance <strong>Rs. 200.00</strong>")));
    }

    @Test
    void theRunningBalanceFollowsTheDatesNotTheOrderOfTyping() throws Exception {
        record("CREDIT", "100", "2026-12-30", "second");
        record("CREDIT", "10", "2026-12-30", "third, same day");
        record("CREDIT", "1000", "2026-12-01", "first, typed last");

        List<HistoryRow> history = entryService.history(shopId, customerId); // newest first
        assertThat(history).extracting(HistoryRow::note)
                .containsExactly("third, same day", "second", "first, typed last");
        assertThat(history).extracting(row -> row.balance().intValueExact()).containsExactly(1110, 1100, 1000);
    }

    @Test
    void badEntriesAreRejectedWithAMessage() throws Exception {
        record("CREDIT", "0", "2026-12-31", "").andExpect(content().string(containsString("must be more than zero")));
        record("CREDIT", "-5", "2026-12-31", "").andExpect(content().string(containsString("must be more than zero")));
        record("CREDIT", "1.005", "2026-12-31", "").andExpect(content().string(containsString("2 after the point")));
        record("CREDIT", "12345678901", "2026-12-31", "").andExpect(content().string(containsString("at most 10 digits")));
        record("CREDIT", "abc", "2026-12-31", "").andExpect(content().string(containsString("Enter the amount in numbers")));
        record("CREDIT", "", "2026-12-31", "").andExpect(content().string(containsString("Enter the amount")));
        record("CREDIT", "5", "2027-01-01", "").andExpect(content().string(containsString("cannot be in the future")));
        record("GIFT", "5", "2026-12-31", "").andExpect(status().isOk());
        assertThat(entries.count()).isZero();
    }

    @Test
    void theSameFormSentTwiceSavesOneEntry() throws Exception {
        String key = UUID.randomUUID().toString();
        String[] form = {"type", "CREDIT", "amount", "500", "entryDate", "2026-12-31", "requestKey", key};

        shop.submit(page, page + "/entries", form).andExpect(redirectedUrl(page));
        shop.open(page).andExpect(content().string(containsString("Saved: Udhaar given Rs. 500.00")));
        shop.submit(page, page + "/entries", form).andExpect(redirectedUrl(page));
        shop.open(page).andExpect(content().string(containsString("Already saved: Udhaar given Rs. 500.00")));

        assertThat(entries.count()).isEqualTo(1);
        assertThat(entryService.balance(shopId, customerId)).isEqualByComparingTo("500");
    }

    /** A real double tap: the second request arrives before the first one is finished. */
    @Test
    void theSameFormSentManyTimesAtOnceSavesOneEntry() throws Exception {
        EntryForm form = new EntryForm(TODAY);
        form.setType(EntryType.CREDIT);
        form.setAmount(new BigDecimal("500"));

        Callable<RecordedEntry> send = () -> entryService.record(shopId, customerId, form);
        try (ExecutorService threads = Executors.newFixedThreadPool(5)) {
            List<Future<RecordedEntry>> results = threads.invokeAll(List.of(send, send, send, send, send));
            int added = 0;
            for (Future<RecordedEntry> result : results) {
                added += result.get().duplicate() ? 0 : 1;
            }
            assertThat(added).isEqualTo(1);
        }
        assertThat(entries.count()).isEqualTo(1);
    }

    @Test
    void anotherShopCannotAddAnEntry() throws Exception {
        Browser other = new Browser(context);
        other.signUpAndLogIn("b@example.com");

        other.submit("/customers/new", page + "/entries", "type", "CREDIT", "amount", "5",
                "entryDate", "2026-12-31", "requestKey", UUID.randomUUID().toString()).andExpect(status().isNotFound());
        other.submit("/customers/new", page + "/entries", "amount", "").andExpect(status().isNotFound());
        assertThat(entries.count()).isZero();
    }

    private ResultActions record(String type, String amount, String date, String note) throws Exception {
        return shop.submit(page, page + "/entries", "type", type, "amount", amount, "entryDate", date,
                "note", note, "requestKey", UUID.randomUUID().toString());
    }
}
