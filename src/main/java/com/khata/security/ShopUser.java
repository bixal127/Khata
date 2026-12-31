package com.khata.security;

import com.khata.domain.Shop;
import org.springframework.security.core.userdetails.User;

import java.util.List;

/**
 * The logged-in shop. Controllers take the shop id from here, never from a form or a URL.
 * It extends Spring's own User, which removes the password hash after login, so the hash
 * is not written to the session table.
 */
public class ShopUser extends User {

    private static final long serialVersionUID = 1L;

    private final Long shopId;
    private final String shopName;

    public ShopUser(Shop shop) {
        super(shop.getEmail(), shop.getPasswordHash(), List.of()); // no roles: every login is a shop
        this.shopId = shop.getId();
        this.shopName = shop.getShopName();
    }

    public Long getShopId() { return shopId; }
    public String getShopName() { return shopName; }
}
