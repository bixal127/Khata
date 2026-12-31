package com.khata.dto;

import com.khata.domain.EntryType;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One entry in a customer's history, with the balance right after it. */
public record HistoryRow(Long id, EntryType type, BigDecimal amount, LocalDate date, String note,
                         BigDecimal balance) {
}
