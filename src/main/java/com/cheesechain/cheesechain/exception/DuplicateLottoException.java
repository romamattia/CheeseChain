package com.cheesechain.cheesechain.exception;

/**
 * Eccezione sollevata quando si tenta di registrare un codice lotto già presente nel sistema.
 */
public class DuplicateLottoException extends RuntimeException {

    public DuplicateLottoException(String message) {
        super(message);
    }
}
