package com.khata.dto;

import com.khata.domain.EntryType;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One entry in a customer's history, with the balance right after it.
 * reversalOf: the entry this one cancels. reversedBy: the entry that cancels this one.
 */
public record HistoryRow(Long id, EntryType type, BigDecimal amount, LocalDate date, String note,
                         Long reversalOf, Long reversedBy, BigDecimal balance) {

    /** A reversal of udhaar is saved as a PAYMENT, but no money came in, so it needs its own words. */
    public String label() {
        if (reversalOf == null) {
            return type.getLabel();
        }
        return type == EntryType.PAYMENT ? "Udhaar reversed" : "Payment reversed";
    }

    public boolean canBeReversed() {
        return reversalOf == null && reversedBy == null;
    }
}
