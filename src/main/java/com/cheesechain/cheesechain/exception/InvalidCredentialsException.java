package com.cheesechain.cheesechain.exception;

/**
 * Eccezione sollevata in caso di credenziali errate o codice 2FA TOTP non valido.
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException(String message) {
        super(message);
    }
}
