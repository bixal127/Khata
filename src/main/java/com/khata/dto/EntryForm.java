package com.khata.dto;

import com.khata.domain.EntryType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** The messages for text that is not a number or a date are in messages.properties. */
public class EntryForm {

    /** Comes from the button that was pressed. */
    @NotNull(message = "Choose Udhaar given or Payment received")
    private EntryType type;

    @NotNull(message = "Enter the amount")
    @Positive(message = "The amount must be more than zero")
    @Digits(integer = 10, fraction = 2, message = "Use at most 10 digits, and 2 after the point")
    private BigDecimal amount;

    /** That it is not in the future is checked in EntryService, which knows today's date in Nepal. */
    @NotNull(message = "Choose the date")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate entryDate;

    @Size(max = 200, message = "Use at most 200 characters")
    private String note;

    /** Made when the page is opened, so sending the same form twice sends the same key. */
    @NotNull(message = "Something is missing. Open this page again and retry.")
    private UUID requestKey;

    public EntryForm() {
    }

    /** An empty form, as shown when the page is opened. */
    public EntryForm(LocalDate today) {
        this.entryDate = today;
        this.requestKey = UUID.randomUUID();
    }

    public EntryType getType() { return type; }
    public void setType(EntryType type) { this.type = type; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public LocalDate getEntryDate() { return entryDate; }
    public void setEntryDate(LocalDate entryDate) { this.entryDate = entryDate; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public UUID getRequestKey() { return requestKey; }
    public void setRequestKey(UUID requestKey) { this.requestKey = requestKey; }
}
