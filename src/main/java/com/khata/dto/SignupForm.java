package com.khata.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.nio.charset.StandardCharsets;

public class SignupForm {

    @NotBlank(message = "Enter the shop's name")
    @Size(max = 100, message = "Use at most 100 characters")
    private String shopName;

    @NotBlank(message = "Enter your name")
    @Size(max = 100, message = "Use at most 100 characters")
    private String ownerName;

    /** At most 100, because Spring Session keeps the login name in a VARCHAR(100) column. */
    @NotBlank(message = "Enter your email")
    @Email(message = "Enter a valid email, like name@example.com")
    @Size(max = 100, message = "Use at most 100 characters")
    private String email;

    @NotNull(message = "Choose a password")
    @Size(min = 8, message = "Use at least 8 characters")
    private String password;

    /** BCrypt accepts at most 72 bytes. That is 72 English letters, but only 24 Nepali ones. */
    @AssertTrue(message = "This password is too long")
    public boolean isPasswordWithinLimit() {
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    public String getShopName() { return shopName; }
    public void setShopName(String shopName) { this.shopName = shopName; }
    public String getOwnerName() { return ownerName; }
    public void setOwnerName(String ownerName) { this.ownerName = ownerName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
}
