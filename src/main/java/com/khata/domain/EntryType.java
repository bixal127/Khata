package com.khata.domain;

/** The words are shown to the shopkeeper everywhere, so they are written only here. */
public enum EntryType {

    CREDIT("Udhaar given"),
    PAYMENT("Payment received");

    private final String label;

    EntryType(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }

    public EntryType opposite() {
        return this == CREDIT ? PAYMENT : CREDIT;
    }
}
