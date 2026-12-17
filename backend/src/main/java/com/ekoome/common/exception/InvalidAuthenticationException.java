package com.ekoome.common.exception;

public class InvalidAuthenticationException extends RuntimeException {

    public InvalidAuthenticationException() {
        super("Authentication failed");
    }
}
