package com.khata.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class AppConfig {

    /**
     * The only source of "now" in the app. It is fixed to Nepal time because the hosted server
     * runs in UTC, where the date is still yesterday until 5:45 in the morning in Nepal.
     * Tests replace it with a fixed clock.
     */
    @Bean
    public Clock clock() {
        return Clock.system(ZoneId.of("Asia/Kathmandu"));
    }
}
