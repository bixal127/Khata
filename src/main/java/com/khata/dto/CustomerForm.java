package com.khata.dto;

import com.khata.domain.Customer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** It has no shop id on purpose: the shop always comes from the login. */
public class CustomerForm {

    @NotBlank(message = "Enter the customer's name")
    @Size(max = 100, message = "Use at most 100 characters")
    private String name;

    /** Empty, or 7 to 15 digits. Spaces and dashes are allowed here and removed when saving. */
    @Pattern(regexp = "[ -]*|[ -]*(\\+[ -]*)?[0-9]([ -]*[0-9]){6,14}[ -]*",
            message = "Enter a valid phone number, or leave it empty")
    private String phone;

    @Size(max = 200, message = "Use at most 200 characters")
    private String address;

    public CustomerForm() {
    }

    /** Fills the edit form with what is saved now. */
    public CustomerForm(Customer customer) {
        this.name = customer.getName();
        this.phone = customer.getPhone();
        this.address = customer.getAddress();
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
}
