package com.khata.service;

import com.khata.domain.Customer;
import com.khata.dto.CustomerForm;
import com.khata.dto.CustomerRow;
import com.khata.exception.NotFoundException;
import com.khata.repository.CustomerRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
public class CustomerService {

    static final int PAGE_SIZE = 20;

    private final CustomerRepository customers;
    private final Clock clock;

    public CustomerService(CustomerRepository customers, Clock clock) {
        this.customers = customers;
        this.clock = clock;
    }

    /** The one way to load a customer. Another shop's customer is "not found", like a missing one. */
    public Customer get(Long shopId, Long customerId) {
        return customers.findByIdAndShopId(customerId, shopId)
                .orElseThrow(() -> new NotFoundException("Customer not found"));
    }

    /** Finds the text anywhere in the name or phone. An empty text finds every customer. */
    public Page<CustomerRow> search(Long shopId, String text, int pageNumber) {
        String name = text.strip();
        PageRequest page = PageRequest.of(Math.max(pageNumber, 0), PAGE_SIZE);
        return customers.search(shopId, containing(name), containing(withoutSeparators(name)), page);
    }

    public Customer add(Long shopId, CustomerForm form) {
        return customers.save(new Customer(shopId, form.getName().strip(), cleanPhone(form.getPhone()),
                cleanAddress(form.getAddress()), LocalDateTime.now(clock)));
    }

    /** No save() needed: inside a transaction, JPA writes the changes of a loaded entity by itself. */
    @Transactional
    public void edit(Long shopId, Long customerId, CustomerForm form) {
        get(shopId, customerId).edit(form.getName().strip(), cleanPhone(form.getPhone()),
                cleanAddress(form.getAddress()));
    }

    /** % and _ have a special meaning in LIKE. The "!" makes them ordinary characters. */
    private static String containing(String text) {
        return "%" + text.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    /** 98-4123 4567 and 9841234567 are the same phone, so only the digits are saved and searched. */
    private static String cleanPhone(String phone) {
        return phone == null ? null : nullIfEmpty(withoutSeparators(phone));
    }

    private static String cleanAddress(String address) {
        return address == null ? null : nullIfEmpty(address.strip());
    }

    private static String withoutSeparators(String text) {
        return text.replaceAll("[ -]", "");
    }

    private static String nullIfEmpty(String text) {
        return text.isEmpty() ? null : text;
    }
}
