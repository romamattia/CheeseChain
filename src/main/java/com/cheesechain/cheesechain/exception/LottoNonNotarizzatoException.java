package com.cheesechain.cheesechain.exception;

/**
 * Eccezione sollevata quando si chiede il QR Code di un lotto non ancora confermato su blockchain.
 */
public class LottoNonNotarizzatoException extends RuntimeException {

    public LottoNonNotarizzatoException(String message) {
        super(message);
    }
}
