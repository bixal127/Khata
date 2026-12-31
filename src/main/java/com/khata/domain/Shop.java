package com.khata.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** One shop, which is also one login. */
@Entity
@Table(name = "shops")
public class Shop {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String shopName;
    private String ownerName;
    private String email;
    private String passwordHash;
    private LocalDateTime createdAt;

    /** Needed by JPA. */
    protected Shop() {
    }

    public Shop(String shopName, String ownerName, String email, String passwordHash, LocalDateTime createdAt) {
        this.shopName = shopName;
        this.ownerName = ownerName;
        this.email = email;
        this.passwordHash = passwordHash;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public String getShopName() { return shopName; }
    public String getOwnerName() { return ownerName; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
