package com.cheesechain.cheesechain.exception;

/**
 * Eccezione sollevata quando si tenta di registrare un caseificio con un'email già presente.
 */
public class EmailAlreadyExistsException extends RuntimeException {

    public EmailAlreadyExistsException(String message) {
        super(message);
    }
}
