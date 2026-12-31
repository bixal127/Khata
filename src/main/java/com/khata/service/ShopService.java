package com.khata.service;

import com.khata.domain.Shop;
import com.khata.dto.SignupForm;
import com.khata.exception.EmailTakenException;
import com.khata.repository.ShopRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;

@Service
public class ShopService {

    private final ShopRepository shops;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public ShopService(ShopRepository shops, PasswordEncoder passwordEncoder, Clock clock) {
        this.shops = shops;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    /**
     * The unique constraint on email decides whether the email is free. Checking first with a
     * query would not be enough: two sign-ups at the same moment could both pass the check.
     */
    public void signUp(SignupForm form) {
        Shop shop = new Shop(
                form.getShopName().strip(),
                form.getOwnerName().strip(),
                normalise(form.getEmail()),
                passwordEncoder.encode(form.getPassword()),
                LocalDateTime.now(clock));
        try {
            shops.save(shop);
        } catch (DataIntegrityViolationException ex) {
            throw new EmailTakenException();
        }
    }

    public Optional<Shop> findByEmail(String email) {
        return shops.findByEmail(normalise(email));
    }

    /** Sita@Example.com and sita@example.com are the same account. Postgres would not think so. */
    private static String normalise(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
