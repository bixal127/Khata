package com.khata.config;

import com.khata.domain.Entry;
import com.khata.domain.EntryType;
import com.khata.dto.CustomerForm;
import com.khata.dto.EntryForm;
import com.khata.dto.SignupForm;
import com.khata.exception.EmailTakenException;
import com.khata.service.CustomerService;
import com.khata.service.EntryService;
import com.khata.service.ShopService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.event.InteractiveAuthenticationSuccessEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;

import static com.khata.domain.EntryType.CREDIT;
import static com.khata.domain.EntryType.PAYMENT;

/**
 * Adds the demo shop when the app starts, if it is not there yet, and makes it fresh again at the first
 * demo login of each day. Turn it off with DEMO_ENABLED=false.
 * It uses the same services as the pages, so the demo data follows the same rules as real data.
 */
@Component
@ConditionalOnProperty(name = "app.demo.enabled", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final DemoAccount demo;
    private final ShopService shopService;
    private final CustomerService customerService;
    private final EntryService entryService;
    private final TransactionTemplate transaction;
    private final JdbcTemplate jdbc;

    public DemoDataSeeder(DemoAccount demo, ShopService shopService, CustomerService customerService,
                          EntryService entryService, TransactionTemplate transaction, JdbcTemplate jdbc) {
        this.demo = demo;
        this.shopService = shopService;
        this.customerService = customerService;
        this.entryService = entryService;
        this.transaction = transaction;
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (shopService.findByEmail(demo.getEmail()).isPresent()) {
            return;
        }
        try {
            // All or nothing: if the app stops halfway, the next start begins again
            transaction.executeWithoutResult(status -> addDemoShop());
            log.info("Demo shop added");
        } catch (EmailTakenException ex) {
            log.info("Another copy of the app is adding the demo shop");
        }
    }

    /**
     * Runs after every login that used the login form, before the next page opens. A timer at midnight
     * would not work on the free server, because it sleeps when nobody uses it.
     */
    @EventListener
    public void afterLogin(InteractiveAuthenticationSuccessEvent event) {
        if (!event.getAuthentication().getName().equals(demo.getEmail())) {
            return;
        }
        try {
            transaction.executeWithoutResult(status -> resetIfOld());
        } catch (DataAccessException ex) {
            // Yesterday's data is better than no login. The next demo login tries again.
            log.warn("The demo shop could not be reset", ex);
        }
    }

    /**
     * The only code that deletes entries. That is against the rules of a real khata, so it can only
     * reach the demo shop. The shop itself stays, so visitors who are logged in stay logged in.
     */
    private void resetIfOld() {
        // "for update" makes a second login at the same moment wait here. Then it finds a fresh shop.
        Long shop = jdbc.queryForObject("select id from shops where email = ? for update", Long.class, demo.getEmail());
        Integer old = jdbc.queryForObject("select count(*) from customers where shop_id = ? and created_at < ?",
                Integer.class, shop, entryService.today().atStartOfDay());
        if (old == 0) {
            return;
        }
        // Reversals first, because they point at other entries
        jdbc.update("delete from entries where shop_id = ? and reversal_of is not null", shop);
        jdbc.update("delete from entries where shop_id = ?", shop);
        jdbc.update("delete from customers where shop_id = ?", shop);
        addCustomers(shop);
        log.info("Demo shop reset");
    }

    private void addDemoShop() {
        SignupForm form = new SignupForm();
        form.setShopName("Ganesh Kirana");
        form.setOwnerName("Demo Owner");
        form.setEmail(demo.getEmail());
        form.setPassword(demo.getPassword());
        shopService.signUp(form);
        addCustomers(shopService.findByEmail(demo.getEmail()).orElseThrow().getId());
    }

    private void addCustomers(Long shop) {
        // The people and phone numbers are made up. The numbers in the middle are "days ago".
        Long sita = customer(shop, "Sita Sharma", "9800000001", "Suryabinayak, Bhaktapur");
        entry(shop, sita, CREDIT, 48, "2400", "Rice, cooking oil");
        entry(shop, sita, PAYMENT, 40, "1000", null);
        entry(shop, sita, CREDIT, 21, "1350.50", "Lentils, sugar, tea");
        entry(shop, sita, PAYMENT, 9, "1500", null);
        entry(shop, sita, CREDIT, 2, "780", "Milk powder, biscuits");

        Long hotel = customer(shop, "Himal Khaja Ghar", "9800000002", "Kamalbinayak, Bhaktapur");
        entry(shop, hotel, CREDIT, 55, "85000", "Monthly supplies");
        entry(shop, hotel, PAYMENT, 35, "60000", "Bank transfer");
        entry(shop, hotel, CREDIT, 25, "92500", "Monthly supplies");
        entry(shop, hotel, CREDIT, 6, "18400", "Gas, flour, oil");
        entry(shop, hotel, PAYMENT, 0, "25000", "Cash");

        Long krishna = customer(shop, "कृष्ण प्रसाद अधिकारी", "9800000003", "भक्तपुर");
        entry(shop, krishna, CREDIT, 30, "3200", "चामल २५ किलो");
        entry(shop, krishna, PAYMENT, 12, "1200", null);
        entry(shop, krishna, CREDIT, 4, "640", "दाल, नुन");

        // Paid in advance
        Long bimala = customer(shop, "Bimala Tamang", "9800000004", null);
        entry(shop, bimala, CREDIT, 18, "950", "Vegetables");
        entry(shop, bimala, PAYMENT, 3, "2000", "Advance for the festival");

        // A mistake and its correction
        Long ram = customer(shop, "Ram Bahadur Thapa", "9800000005", "Thimi");
        entry(shop, ram, CREDIT, 14, "1800", "Rice");
        Entry mistake = entry(shop, ram, CREDIT, 1, "5000", "Typed one zero too many");
        entryService.reverse(shop, mistake.getId());
        entry(shop, ram, CREDIT, 1, "500", "Soap, noodles");

        // Everything paid back
        Long gita = customer(shop, "Gita Shrestha", "9800000006", null);
        entry(shop, gita, CREDIT, 28, "1450", "Cooking gas");
        entry(shop, gita, PAYMENT, 0, "1450", null);

        Long hari = customer(shop, "Hari Karki", null, "Next to the school");
        entry(shop, hari, CREDIT, 50, "4300", "Rice, oil, spices");
        entry(shop, hari, CREDIT, 33, "2150", null);
        entry(shop, hari, PAYMENT, 20, "2000", null);

        Long maya = customer(shop, "माया गुरुङ", "9800000008", null);
        entry(shop, maya, CREDIT, 11, "875.75", "तरकारी, अण्डा");
        entry(shop, maya, PAYMENT, 0, "500", null);

        Long suresh = customer(shop, "Suresh Maharjan", "9800000009", "Lokanthali");
        entry(shop, suresh, CREDIT, 8, "12600", "Cement, 10 bags");
        entry(shop, suresh, PAYMENT, 5, "5000", null);

        customer(shop, "Anita Rai", "9800000010", null); // no entries yet
    }

    private Long customer(Long shopId, String name, String phone, String address) {
        CustomerForm form = new CustomerForm();
        form.setName(name);
        form.setPhone(phone);
        form.setAddress(address);
        return customerService.add(shopId, form).getId();
    }

    private Entry entry(Long shopId, Long customerId, EntryType type, int daysAgo, String amount, String note) {
        EntryForm form = new EntryForm(entryService.today().minusDays(daysAgo));
        form.setType(type);
        form.setAmount(new BigDecimal(amount));
        form.setNote(note);
        return entryService.record(shopId, customerId, form).entry();
    }
}
