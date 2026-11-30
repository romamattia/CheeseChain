package com.cheesechain.cheesechain.exception;

/**
 * Eccezione sollevata quando una risorsa richiesta non esiste.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
