package com.khata.service;

import com.khata.domain.Customer;
import com.khata.domain.Shop;
import com.khata.dto.SharedKhata;
import com.khata.exception.NotFoundException;
import com.khata.repository.CustomerRepository;
import com.khata.repository.ShopRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Base64;

/** The private link of a customer. Whoever has the link can read that one khata, without a login. */
@Service
public class ShareService {

    private static final int TOKEN_BYTES = 32;

    private final CustomerRepository customers;
    private final ShopRepository shops;
    private final CustomerService customerService;
    private final EntryService entryService;
    private final SecureRandom random = new SecureRandom();

    public ShareService(CustomerRepository customers, ShopRepository shops,
                        CustomerService customerService, EntryService entryService) {
        this.customers = customers;
        this.shops = shops;
        this.customerService = customerService;
        this.entryService = entryService;
    }

    /** Turns the link on. If it was on already, the new token replaces the old one, which stops working. */
    @Transactional
    public void turnOn(Long shopId, Long customerId) {
        customerService.get(shopId, customerId).setShareToken(newToken());
    }

    @Transactional
    public void turnOff(Long shopId, Long customerId) {
        customerService.get(shopId, customerId).setShareToken(null);
    }

    /** The only place that finds a customer without a login: here the token is the permission. */
    public SharedKhata open(String token) {
        Customer customer = customers.findByShareToken(token)
                .orElseThrow(() -> new NotFoundException("Link not found"));
        Shop shop = shops.findById(customer.getShopId()).orElseThrow();
        return new SharedKhata(shop.getShopName(), customer.getName(),
                entryService.balance(shop.getId(), customer.getId()),
                entryService.history(shop.getId(), customer.getId()));
    }

    /** 32 random bytes, written with letters, digits, "-" and "_" so they fit in a web address. */
    private String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
