package com.khata.dto;

import java.math.BigDecimal;

/** One customer in the list, with the balance. */
public record CustomerRow(Long id, String name, String phone, BigDecimal balance) {
}
