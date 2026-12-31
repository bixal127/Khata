package com.khata.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * One line in the khata. It is never changed after it is saved: there are no setters,
 * and @Immutable makes Hibernate ignore any change.
 */
@Entity
@Immutable
@Table(name = "entries")
public class Entry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long shopId;
    private Long customerId;

    @Enumerated(EnumType.STRING)
    private EntryType type;

    private BigDecimal amount;
    private LocalDate entryDate;
    private String note;
    private Long reversalOf;
    private String requestKey;
    private LocalDateTime createdAt;

    /** Needed by JPA. */
    protected Entry() {
    }

    public Entry(Customer customer, EntryType type, BigDecimal amount, LocalDate entryDate, String note,
                 String requestKey, LocalDateTime createdAt) {
        this.shopId = customer.getShopId();
        this.customerId = customer.getId();
        this.type = type;
        this.amount = amount;
        this.entryDate = entryDate;
        this.note = note;
        this.requestKey = requestKey;
        this.createdAt = createdAt;
    }

    /** A new entry that cancels the original: opposite type, same amount, pointing at it. */
    public static Entry reversing(Entry original, LocalDate entryDate, String requestKey, LocalDateTime createdAt) {
        Entry reversal = new Entry();
        reversal.shopId = original.shopId;
        reversal.customerId = original.customerId;
        reversal.type = original.type.opposite();
        reversal.amount = original.amount;
        reversal.entryDate = entryDate;
        reversal.reversalOf = original.id;
        reversal.requestKey = requestKey;
        reversal.createdAt = createdAt;
        return reversal;
    }

    public Long getId() { return id; }
    public Long getShopId() { return shopId; }
    public Long getCustomerId() { return customerId; }
    public EntryType getType() { return type; }
    public BigDecimal getAmount() { return amount; }
    public LocalDate getEntryDate() { return entryDate; }
    public String getNote() { return note; }
    public Long getReversalOf() { return reversalOf; }
    public String getRequestKey() { return requestKey; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
