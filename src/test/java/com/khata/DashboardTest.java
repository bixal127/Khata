package com.khata;

import com.khata.domain.Entry;
import com.khata.domain.EntryType;
import com.khata.dto.CustomerForm;
import com.khata.dto.CustomerRow;
import com.khata.dto.Dashboard;
import com.khata.dto.EntryForm;
import com.khata.service.CustomerService;
import com.khata.service.DashboardService;
import com.khata.service.EntryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDate;

import static com.khata.TestClock.TODAY;
import static com.khata.domain.EntryType.CREDIT;
import static com.khata.domain.EntryType.PAYMENT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

@IntegrationTest
class DashboardTest {

    static final LocalDate YESTERDAY = TODAY.minusDays(1);

    @Autowired WebApplicationContext context;
    @Autowired DashboardService dashboardService;
    @Autowired CustomerService customerService;
    @Autowired EntryService entryService;
    @Autowired JdbcTemplate jdbc;

    Browser browser;
    Long shopA;
    Long shopB;

    @BeforeEach
    void twoShops() throws Exception {
        TestDatabase.clear(jdbc);
        browser = new Browser(context);
        shopA = signUp(browser, "a@example.com");
        shopB = signUp(new Browser(context), "b@example.com");
    }

    @Test
    void aNewShopSeesZeros() throws Exception {
        Dashboard dashboard = dashboardService.load(shopA);

        assertThat(dashboard.totalOwed()).isEqualByComparingTo("0");
        assertThat(dashboard.collectedToday()).isEqualByComparingTo("0");
        browser.open("/dashboard").andExpect(content().string(containsString("Nobody owes you anything right now")));
    }

    @Test
    void anAdvanceDoesNotMakeTheTotalOwedSmaller() throws Exception {
        record(shopA, customer(shopA, "Sita"), CREDIT, "125000", TODAY);
        record(shopA, customer(shopA, "Ram"), PAYMENT, "400", YESTERDAY); // paid in advance
        record(shopB, customer(shopB, "Gita"), CREDIT, "9999", TODAY);

        assertThat(dashboardService.load(shopA).totalOwed()).isEqualByComparingTo("125000");
        browser.open("/dashboard").andExpect(content().string(containsString("Rs. 1,25,000.00")));
    }

    @Test
    void collectedTodayIsOnlyRealPaymentsDatedToday() {
        Long sita = customer(shopA, "Sita");
        record(shopA, sita, PAYMENT, "100", TODAY);
        record(shopA, sita, PAYMENT, "20.50", TODAY);
        record(shopA, sita, PAYMENT, "1000", YESTERDAY);
        record(shopB, customer(shopB, "Gita"), PAYMENT, "5000", TODAY);

        // A payment that was reversed does not count
        entryService.reverse(shopA, record(shopA, sita, PAYMENT, "300", TODAY).getId());
        // A reversal of udhaar is saved as a PAYMENT dated today, but no money came in
        entryService.reverse(shopA, record(shopA, sita, CREDIT, "700", YESTERDAY).getId());

        assertThat(dashboardService.load(shopA).collectedToday()).isEqualByComparingTo("120.50");
    }

    @Test
    void theFiveCustomersWhoOweTheMostComeFirst() {
        for (int amount = 100; amount <= 600; amount += 100) {
            record(shopA, customer(shopA, "Owes " + amount), CREDIT, String.valueOf(amount), TODAY);
        }
        Long paid = customer(shopA, "Paid back");
        record(shopA, paid, CREDIT, "9000", YESTERDAY);
        record(shopA, paid, PAYMENT, "9000", TODAY);
        record(shopB, customer(shopB, "Other shop"), CREDIT, "8000", TODAY);

        assertThat(dashboardService.load(shopA).owingMost()).extracting(CustomerRow::name)
                .containsExactly("Owes 600", "Owes 500", "Owes 400", "Owes 300", "Owes 200");
    }

    @Test
    void customersWhoOweNothingAreLeftOut() {
        customer(shopA, "No entries");
        record(shopA, customer(shopA, "Advance"), PAYMENT, "50", TODAY);

        assertThat(dashboardService.load(shopA).owingMost()).isEmpty();
    }

    private Long signUp(Browser shop, String email) throws Exception {
        shop.signUpAndLogIn(email);
        return jdbc.queryForObject("SELECT id FROM shops WHERE email = ?", Long.class, email);
    }

    private Long customer(Long shopId, String name) {
        CustomerForm form = new CustomerForm();
        form.setName(name);
        return customerService.add(shopId, form).getId();
    }

    private Entry record(Long shopId, Long customerId, EntryType type, String amount, LocalDate date) {
        EntryForm form = new EntryForm(date);
        form.setType(type);
        form.setAmount(new BigDecimal(amount));
        return entryService.record(shopId, customerId, form).entry();
    }
}
