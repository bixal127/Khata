package com.khata.security;

import com.khata.service.ShopService;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/** Spring Security calls this at login, then compares the password itself. */
@Service
public class ShopUserDetailsService implements UserDetailsService {

    private final ShopService shopService;

    public ShopUserDetailsService(ShopService shopService) {
        this.shopService = shopService;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        return shopService.findByEmail(email)
                .map(ShopUser::new)
                .orElseThrow(() -> new UsernameNotFoundException("No shop with this email"));
    }
}
