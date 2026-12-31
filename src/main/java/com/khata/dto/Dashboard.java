package com.khata.dto;

import java.math.BigDecimal;
import java.util.List;

public record Dashboard(BigDecimal totalOwed, BigDecimal collectedToday, List<CustomerRow> owingMost) {
}
