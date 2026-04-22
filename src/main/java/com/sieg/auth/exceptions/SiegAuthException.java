package com.sieg.auth.exceptions;

public class SiegAuthException extends RuntimeException {

    public SiegAuthException(String message) {
        super(message);
    }

    public SiegAuthException(String message, Throwable cause) {
        super(message, cause);
    }
}
