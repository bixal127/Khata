package com.khata.exception;

public class EmailTakenException extends RuntimeException {

    public EmailTakenException() {
        super("This email already has an account. Log in instead.");
    }
}
