package com.khata;

import com.khata.domain.Entry;
import com.khata.domain.EntryType;
import com.khata.dto.EntryForm;
import com.khata.dto.HistoryRow;
import com.khata.dto.Statement;
import com.khata.service.EntryService;
import com.khata.service.StatementService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDate;

import static com.khata.domain.EntryType.CREDIT;
import static com.khata.domain.EntryType.PAYMENT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class StatementTest {

    static final String DECEMBER = "/statement.pdf?from=2026-12-01&to=2026-12-31";

    @Autowired WebApplicationContext context;
    @Autowired EntryService entryService;
    @Autowired StatementService statementService;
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
        page = shop.submit("/customers/new", "/customers", "name", "सीता शर्मा")
                .andReturn().getResponse().getRedirectedUrl();
        customerId = Long.valueOf(page.substring("/customers/".length()));
        shopId = jdbc.queryForObject("SELECT shop_id FROM customers WHERE id = ?", Long.class, customerId);
    }

    @Test
    void openingAndClosingBalancesAreRightForTheRange() {
        record(CREDIT, "1000", "2026-11-30");  // before: only in the opening balance
        record(PAYMENT, "300.50", "2026-12-01"); // first day
        record(CREDIT, "50", "2026-12-10");
        record(CREDIT, "7", "2026-12-15");     // last day
        record(CREDIT, "9999", "2026-12-16");  // after: not in the statement at all

        Statement statement = statement("2026-12-01", "2026-12-15");

        assertThat(statement.opening()).isEqualByComparingTo("1000");
        assertThat(statement.rows()).extracting(HistoryRow::date).containsExactly( // oldest first
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 15));
        assertThat(statement.rows()).extracting(HistoryRow::balance)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("699.50"), new BigDecimal("749.50"), new BigDecimal("756.50"));
        assertThat(statement.closing()).isEqualByComparingTo("756.50");
    }

    @Test
    void aReversalDoesNotChangeAnOlderStatement() {
        Entry wrong = record(CREDIT, "500", "2026-11-10");
        assertThat(statement("2026-11-01", "2026-11-30").closing()).isEqualByComparingTo("500");

        entryService.reverse(shopId, wrong.getId()); // dated today, 31 December

        assertThat(statement("2026-11-01", "2026-11-30").closing()).isEqualByComparingTo("500");
        assertThat(statement("2026-12-01", "2026-12-31").opening()).isEqualByComparingTo("500");
        assertThat(statement("2026-12-01", "2026-12-31").closing()).isEqualByComparingTo("0");
    }

    @Test
    void aRangeWithoutEntriesHasTheSameOpeningAndClosing() {
        record(PAYMENT, "200", "2026-11-10"); // an advance

        Statement statement = statement("2026-12-01", "2026-12-31");

        assertThat(statement.rows()).isEmpty();
        assertThat(statement.opening()).isEqualByComparingTo("-200");
        assertThat(statement.closing()).isEqualByComparingTo("-200");
    }

    @Test
    void thePdfShowsTheStatement() throws Exception {
        record(CREDIT, "125000", "2026-11-30");
        record(PAYMENT, "125200", "2026-12-31");

        byte[] pdf = shop.open(page + DECEMBER)
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andReturn().getResponse().getContentAsByteArray();

        try (PdfReader reader = new PdfReader(pdf)) {
            assertThat(new PdfTextExtractor(reader).getTextFromPage(1))
                    .contains("Shop of a@example.com", "1 Dec 2026 to 31 Dec 2026",
                            "Opening balance", "Owes Rs. 1,25,000.00",
                            "Payment received", "Rs. 1,25,200.00",
                            "Closing balance", "Advance Rs. 200.00");
        }
    }

    @Test
    void aLongStatementWithUnusualNotesIsStillDrawn() throws Exception {
        for (int i = 0; i < 60; i++) {
            record(CREDIT, "10", "2026-12-20", i % 2 == 0 ? "चामल २० किलो 🙂" : "x".repeat(200));
        }

        byte[] pdf = shop.open(page + DECEMBER).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        try (PdfReader reader = new PdfReader(pdf)) {
            assertThat(reader.getNumberOfPages()).isGreaterThan(1);
            assertThat(new PdfTextExtractor(reader).getTextFromPage(2)).contains("Balance"); // heading repeated
        }
    }

    @Test
    void wrongDatesGoBackWithAMessage() throws Exception {
        shop.open(page); // shows and clears the "Customer added" message

        shop.open(page + "/statement.pdf?from=2026-12-31&to=2026-12-01").andExpect(redirectedUrl(page));
        shop.open(page).andExpect(content().string(containsString("must not be after the last day")));

        shop.open(page + "/statement.pdf?from=2026-12-01&to=2027-01-01").andExpect(redirectedUrl(page));
        shop.open(page).andExpect(content().string(containsString("cannot end in the future")));

        shop.open(page + "/statement.pdf?from=abc&to=2026-12-31").andExpect(status().isBadRequest());
    }

    @Test
    void anotherShopGetsNotFound() throws Exception {
        Browser other = new Browser(context);
        other.signUpAndLogIn("b@example.com");

        other.open(page + DECEMBER).andExpect(status().isNotFound());
        other.open(page + "/statement.pdf?from=2026-12-31&to=2026-12-01").andExpect(status().isNotFound());
        new Browser(context).open(page + DECEMBER).andExpect(redirectedUrl("/login"));
    }

    private Statement statement(String from, String to) {
        return statementService.create(shopId, customerId, LocalDate.parse(from), LocalDate.parse(to));
    }

    private Entry record(EntryType type, String amount, String date) {
        return record(type, amount, date, null);
    }

    private Entry record(EntryType type, String amount, String date, String note) {
        EntryForm form = new EntryForm(LocalDate.parse(date));
        form.setType(type);
        form.setAmount(new BigDecimal(amount));
        form.setNote(note);
        return entryService.record(shopId, customerId, form).entry();
    }
}
