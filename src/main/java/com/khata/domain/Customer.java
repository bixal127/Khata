package com.khata.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** A person who buys on credit from one shop. */
@Entity
@Table(name = "customers")
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Only the id, not the Shop object: every query filters on it, and no page needs more. */
    private Long shopId;

    private String name;
    private String phone;
    private String address;

    /** The secret part of the private link. Null means the link is off. */
    private String shareToken;

    private LocalDateTime createdAt;

    /** Needed by JPA. */
    protected Customer() {
    }

    public Customer(Long shopId, String name, String phone, String address, LocalDateTime createdAt) {
        this.shopId = shopId;
        this.createdAt = createdAt;
        edit(name, phone, address);
    }

    public void edit(String name, String phone, String address) {
        this.name = name;
        this.phone = phone;
        this.address = address;
    }

    public Long getId() { return id; }
    public Long getShopId() { return shopId; }
    public String getName() { return name; }
    public String getPhone() { return phone; }
    public String getAddress() { return address; }
    public String getShareToken() { return shareToken; }
    public void setShareToken(String shareToken) { this.shareToken = shareToken; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
