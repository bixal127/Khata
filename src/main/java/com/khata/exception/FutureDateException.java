package com.khata.exception;

public class FutureDateException extends RuntimeException {

    public FutureDateException() {
        super("The date cannot be in the future");
    }
}
