package com.khata;

import jakarta.servlet.Filter;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Acts like one person's browser in a test: it keeps the session between requests, and it sends
 * a form by first opening the page and copying the CSRF token, so the real security rules run.
 */
public class Browser {

    private static final Pattern CSRF = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"");

    private final MockMvc mvc;
    private MockHttpSession session = new MockHttpSession();

    public Browser(WebApplicationContext context) {
        Filter security = context.getBean("springSecurityFilterChain", Filter.class);
        DefaultMockMvcBuilder builder = MockMvcBuilders.webAppContextSetup(context);
        this.mvc = builder.addFilters(security).build();
    }

    /** Opens a page. Parameters are name, value, name, value... */
    public ResultActions open(String path, String... params) throws Exception {
        MockHttpServletRequestBuilder request = get(path);
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        return send(request);
    }

    /** Opens the page that holds the form, then sends the form. Fields are name, value, name, value... */
    public ResultActions submit(String formPage, String action, String... fields) throws Exception {
        String html = open(formPage).andReturn().getResponse().getContentAsString();
        Matcher token = CSRF.matcher(html);
        if (!token.find()) {
            throw new AssertionError("No form with a CSRF token on " + formPage);
        }
        return submitWithoutToken(action, fields, "_csrf", token.group(1));
    }

    public ResultActions submitWithoutToken(String action, String[] fields, String... extra) throws Exception {
        MockHttpServletRequestBuilder request = post(action);
        for (String[] pairs : new String[][]{fields, extra}) {
            for (int i = 0; i < pairs.length; i += 2) {
                request.param(pairs[i], pairs[i + 1]);
            }
        }
        return send(request);
    }

    public ResultActions logIn(String email, String password) throws Exception {
        return submit("/login", "/login", "email", email, "password", password);
    }

    /** A new shop, ready to use, for tests that are not about accounts. */
    public void signUpAndLogIn(String email) throws Exception {
        submit("/signup", "/signup",
                "shopName", "Shop of " + email, "ownerName", "Owner", "email", email, "password", "password123");
        logIn(email, "password123");
    }

    private ResultActions send(MockHttpServletRequestBuilder request) throws Exception {
        if (session.isInvalid()) { // logging out ends the session
            session = new MockHttpSession();
        }
        return mvc.perform(request.session(session));
    }
}
