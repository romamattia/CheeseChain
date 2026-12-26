package com.cheesechain.cheesechain.exception;

/**
 * Eccezione sollevata quando il piano SaaS attivo non comprende la funzionalità richiesta.
 */
public class FunzionalitaNonInclusaException extends RuntimeException {

    public FunzionalitaNonInclusaException(String message) {
        super(message);
    }
}
