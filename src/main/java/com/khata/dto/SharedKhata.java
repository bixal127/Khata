package com.khata.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Everything the customer's private page may show. The phone and address are left out here,
 * so the page cannot show them even by mistake.
 */
public record SharedKhata(String shopName, String customerName, BigDecimal balance, List<HistoryRow> history) {
}
