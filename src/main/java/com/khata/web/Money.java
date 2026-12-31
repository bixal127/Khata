package com.khata.web;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Used in the pages as ${@money.format(amount)}. */
@Component("money")
public class Money {

    /** A balance in words: below zero the customer paid in advance, so no minus sign is shown. */
    public String describeBalance(BigDecimal balance) {
        return switch (balance.signum()) {
            case 1 -> "Owes " + format(balance);
            case -1 -> "Advance " + format(balance.negate());
            default -> "Nothing owed";
        };
    }

    /**
     * 125000 becomes "Rs. 1,25,000.00". Nepali grouping: the last three digits together, then
     * pairs. The pattern puts a comma after each digit that has 3, 5, 7... digits before the point.
     */
    public String format(BigDecimal amount) {
        String plain = amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString();
        return "Rs. " + plain.replaceAll("(\\d)(?=(\\d\\d)+\\d\\.)", "$1,");
    }
}
