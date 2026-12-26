package com.cheesechain.cheesechain.exception;

/**
 * Eccezione sollevata quando la partita IVA indicata appartiene già a un altro caseificio.
 */
public class PartitaIvaAlreadyExistsException extends RuntimeException {

    public PartitaIvaAlreadyExistsException(String message) {
        super(message);
    }
}
