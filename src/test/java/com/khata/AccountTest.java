package com.khata;

import com.khata.domain.Shop;
import com.khata.repository.ShopRepository;
import com.khata.security.ShopUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Sign up, log in and log out, through the real pages and the real database. */
@IntegrationTest
class AccountTest {

    static final String PASSWORD = "correct-horse";

    @Autowired WebApplicationContext context;
    @Autowired ShopRepository shops;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JdbcTemplate jdbc;

    Browser browser;

    @BeforeEach
    void startEmpty() {
        TestDatabase.clear(jdbc);
        browser = new Browser(context);
    }

    @Test
    void signUpSavesTheShopWithAHashedPassword() throws Exception {
        signUp("Sita@Example.com", PASSWORD).andExpect(redirectedUrl("/login"));

        Shop shop = shops.findByEmail("sita@example.com").orElseThrow();
        assertThat(shop.getShopName()).isEqualTo("सीता किराना");
        assertThat(shop.getPasswordHash()).doesNotContain(PASSWORD);
        assertThat(passwordEncoder.matches(PASSWORD, shop.getPasswordHash())).isTrue();
    }

    @Test
    void anEmailCanBeUsedOnlyOnceWhateverItsCapitals() throws Exception {
        signUp("sita@example.com", PASSWORD);

        signUp("SITA@example.com", "another-password")
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("This email already has an account")));
        assertThat(shops.count()).isEqualTo(1);
    }

    @Test
    void badSignUpsAreRejectedWithAMessage() throws Exception {
        signUp("not-an-email", PASSWORD).andExpect(content().string(containsString("Enter a valid email")));
        signUp("a@example.com", "short").andExpect(content().string(containsString("Use at least 8 characters")));
        // 25 Nepali letters are 75 bytes, more than BCrypt accepts
        signUp("a@example.com", "क".repeat(25)).andExpect(content().string(containsString("This password is too long")));
        browser.submit("/signup", "/signup")
                .andExpect(content().string(containsString("Enter the shop&#39;s name")))
                .andExpect(content().string(containsString("Choose a password")));
        assertThat(shops.count()).isZero();
    }

    @Test
    void logInKnowsTheShopAndDropsThePasswordHash() throws Exception {
        signUp("sita@example.com", PASSWORD);

        ResultActions result = browser.logIn("Sita@Example.com", PASSWORD).andExpect(redirectedUrl("/dashboard"));

        SecurityContext saved = (SecurityContext) result.andReturn().getRequest().getSession()
                .getAttribute("SPRING_SECURITY_CONTEXT");
        ShopUser user = (ShopUser) saved.getAuthentication().getPrincipal();
        assertThat(user.getShopId()).isEqualTo(shops.findByEmail("sita@example.com").orElseThrow().getId());
        assertThat(user.getPassword()).isNull();
        browser.open("/dashboard").andExpect(content().string(containsString("सीता किराना")));
        browser.open("/").andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void wrongPasswordAndUnknownEmailGetTheSameAnswer() throws Exception {
        signUp("sita@example.com", PASSWORD);

        browser.logIn("sita@example.com", "wrong-password").andExpect(redirectedUrl("/login?error"));
        browser.logIn("nobody@example.com", PASSWORD).andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void privatePagesNeedALogin() throws Exception {
        browser.open("/dashboard").andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
    }

    @Test
    void logOutEndsTheSession() throws Exception {
        signUp("sita@example.com", PASSWORD);
        browser.logIn("sita@example.com", PASSWORD);

        browser.submit("/dashboard", "/logout").andExpect(redirectedUrl("/login?logout"));
        browser.open("/dashboard").andExpect(redirectedUrl("/login"));
    }

    @Test
    void aFormWithoutACsrfTokenIsRefused() throws Exception {
        browser.submitWithoutToken("/signup", new String[]{"shopName", "X"}).andExpect(status().isForbidden());
    }

    private ResultActions signUp(String email, String password) throws Exception {
        return browser.submit("/signup", "/signup",
                "shopName", " सीता किराना ", "ownerName", "Sita", "email", email, "password", password);
    }
}
