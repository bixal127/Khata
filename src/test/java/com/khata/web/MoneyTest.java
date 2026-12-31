package com.khata.web;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class MoneyTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0             | Rs. 0.00",
            "99.5          | Rs. 99.50",
            "999           | Rs. 999.00",
            "1000          | Rs. 1,000.00",
            "12345.67      | Rs. 12,345.67",
            "125000        | Rs. 1,25,000.00",
            "9999999999.99 | Rs. 9,99,99,99,999.99"})
    void amountsUseNepaliGrouping(BigDecimal amount, String expected) {
        assertThat(new Money().format(amount)).isEqualTo(expected);
    }
}
