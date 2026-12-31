package com.khata.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The login of the demo shop. It is public on purpose: the landing page shows it.
 * Pages use it as ${@demo.email}.
 */
@Component("demo")
public class DemoAccount {

    private final boolean enabled;
    private final String email;
    private final String password;

    public DemoAccount(@Value("${app.demo.enabled}") boolean enabled,
                       @Value("${app.demo.email}") String email,
                       @Value("${app.demo.password}") String password) {
        this.enabled = enabled;
        this.email = email;
        this.password = password;
    }

    public boolean isEnabled() { return enabled; }
    public String getEmail() { return email; }
    public String getPassword() { return password; }
}
