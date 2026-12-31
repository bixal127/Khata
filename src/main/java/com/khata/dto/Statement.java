package com.khata.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * A customer's khata for some days. opening: the balance before the first day. rows: oldest first.
 * closing: the balance at the end of the last day.
 */
public record Statement(String customerName, LocalDate from, LocalDate to,
                        BigDecimal opening, List<HistoryRow> rows, BigDecimal closing) {
}
