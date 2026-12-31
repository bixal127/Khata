package com.khata;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * In every @IntegrationTest it is five past midnight on 31 December 2026 in Nepal.
 * In UTC it is still 30 December, so code that uses the server's date fails the tests.
 */
@TestConfiguration
public class TestClock {

    public static final LocalDate TODAY = LocalDate.of(2026, 12, 31);

    @Bean
    @Primary
    public Clock fixedClock() {
        return Clock.fixed(Instant.parse("2026-12-30T18:20:00Z"), ZoneId.of("Asia/Kathmandu"));
    }
}
