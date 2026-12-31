package com.khata;

import com.khata.domain.Customer;
import com.khata.dto.CustomerRow;
import com.khata.repository.CustomerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.context.WebApplicationContext;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class CustomerTest {

    @Autowired WebApplicationContext context;
    @Autowired CustomerRepository customers;
    @Autowired JdbcTemplate jdbc;

    Browser shopA;
    Browser shopB;

    @BeforeEach
    void twoShops() throws Exception {
        TestDatabase.clear(jdbc);
        shopA = new Browser(context);
        shopA.signUpAndLogIn("a@example.com");
        shopB = new Browser(context);
        shopB.signUpAndLogIn("b@example.com");
    }

    @Test
    void addCleansTheDetailsAndOpensTheCustomer() throws Exception {
        Customer sita = add(shopA, "  सीता शर्मा ", "98-4123 4567", " ");

        assertThat(sita.getName()).isEqualTo("सीता शर्मा");
        assertThat(sita.getPhone()).isEqualTo("9841234567");
        assertThat(sita.getAddress()).isNull();
        shopA.open("/customers/" + sita.getId())
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("सीता शर्मा")));
    }

    @Test
    void badDetailsAreRejectedWithAMessage() throws Exception {
        shopA.submit("/customers/new", "/customers", "name", " ", "phone", "abc", "address", "x".repeat(201))
                .andExpect(content().string(containsString("Enter the customer&#39;s name")))
                .andExpect(content().string(containsString("Enter a valid phone number")))
                .andExpect(content().string(containsString("Use at most 200 characters")));
        assertThat(customers.count()).isZero();
    }

    @Test
    void phoneNumbersAreCheckedByTheirDigits() throws Exception {
        assertThat(add(shopA, "Ram", "+977 984-1234567", "").getPhone()).isEqualTo("+9779841234567");
        for (String bad : List.of("123456", "1234567890123456", "98+41234567")) { // 6 digits, 16 digits, + inside
            shopA.submit("/customers/new", "/customers", "name", "Ram", "phone", bad)
                    .andExpect(content().string(containsString("Enter a valid phone number")));
        }
    }

    @Test
    void editChangesTheDetails() throws Exception {
        Customer ram = add(shopA, "Ram", "9841234567", "Patan");
        String page = "/customers/" + ram.getId();

        shopA.open(page + "/edit").andExpect(content().string(containsString("value=\"Patan\"")));
        shopA.submit(page + "/edit", page, "name", "Ram Thapa", "phone", "", "address", "Bhaktapur")
                .andExpect(redirectedUrl(page));

        Customer saved = customers.findById(ram.getId()).orElseThrow();
        assertThat(saved.getName()).isEqualTo("Ram Thapa");
        assertThat(saved.getPhone()).isNull();
        assertThat(saved.getAddress()).isEqualTo("Bhaktapur");
    }

    @Test
    void searchFindsPartOfANameOrPhone() throws Exception {
        add(shopA, "Ram Thapa", "9841234567", "");
        add(shopA, "सीता शर्मा", "9800000000", "");
        add(shopA, "50% Hari", "", "");

        assertThat(namesFound(shopA, "THAPA")).containsExactly("Ram Thapa");
        assertThat(namesFound(shopA, "शर्मा")).containsExactly("सीता शर्मा");
        assertThat(namesFound(shopA, "41-234")).containsExactly("Ram Thapa");
        assertThat(namesFound(shopA, "%")).containsExactly("50% Hari"); // an ordinary character here
        assertThat(namesFound(shopA, "_")).isEmpty();
        assertThat(namesFound(shopA, "")).hasSize(3);
        shopA.open("/customers?q=nobody").andExpect(content().string(containsString("Nobody matches")));
    }

    @Test
    void theListShowsTwentyCustomersPerPage() throws Exception {
        Long shopId = add(shopA, "Customer 01", "", "").getShopId();
        for (int i = 2; i <= 21; i++) {
            jdbc.update("INSERT INTO customers (shop_id, name, created_at) VALUES (?, ?, CURRENT_TIMESTAMP)",
                    shopId, "Customer %02d".formatted(i));
        }

        assertThat(namesFound(shopA, "")).hasSize(20).startsWith("Customer 01");
        shopA.open("/customers?page=1")
                .andExpect(content().string(containsString("Customer 21")))
                .andExpect(content().string(containsString("Page 2 of 2")));
        shopA.open("/customers?page=-1").andExpect(status().isOk());
        shopA.open("/customers?page=99").andExpect(content().string(containsString("This page is empty")));
    }

    @Test
    void aShopCannotReachAnotherShopsCustomer() throws Exception {
        Customer ram = add(shopA, "Ram", "9841234567", "Patan");
        String page = "/customers/" + ram.getId();

        assertThat(namesFound(shopB, "")).isEmpty();
        assertThat(namesFound(shopB, "Ram")).isEmpty();
        assertThat(namesFound(shopB, "9841234567")).isEmpty();
        shopB.open(page).andExpect(status().isNotFound());
        shopB.open(page + "/edit").andExpect(status().isNotFound());
        shopB.submit("/customers/new", page, "name", "Stolen").andExpect(status().isNotFound());
        shopB.submit("/customers/new", page, "name", "").andExpect(status().isNotFound()); // also with mistakes
        assertThat(customers.findById(ram.getId()).orElseThrow().getName()).isEqualTo("Ram");
    }

    @Test
    void aShopIdInTheFormIsIgnored() throws Exception {
        Long shopAId = add(shopA, "Ram", "", "").getShopId();

        shopB.submit("/customers/new", "/customers", "name", "Gita", "shopId", shopAId.toString());

        assertThat(namesFound(shopA, "")).containsExactly("Ram");
        assertThat(namesFound(shopB, "")).containsExactly("Gita");
    }

    private Customer add(Browser shop, String name, String phone, String address) throws Exception {
        String url = shop.submit("/customers/new", "/customers", "name", name, "phone", phone, "address", address)
                .andExpect(status().is3xxRedirection())
                .andReturn().getResponse().getRedirectedUrl();
        long id = Long.parseLong(url.substring("/customers/".length()));
        return customers.findById(id).orElseThrow();
    }

    /** What the list page really received, in order. */
    @SuppressWarnings("unchecked")
    private List<String> namesFound(Browser shop, String text) throws Exception {
        Iterable<CustomerRow> page = (Iterable<CustomerRow>) shop.open("/customers", "q", text)
                .andExpect(status().isOk())
                .andReturn().getModelAndView().getModel().get("customers");
        List<String> names = new ArrayList<>();
        page.forEach(c -> names.add(c.name()));
        return names;
    }
}
