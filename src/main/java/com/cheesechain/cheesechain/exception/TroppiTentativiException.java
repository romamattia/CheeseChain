package com.cheesechain.cheesechain.exception;

/**
 * Eccezione sollevata quando la 2FA è bloccata temporaneamente per troppi codici errati.
 */
public class TroppiTentativiException extends RuntimeException {

    public TroppiTentativiException(String message) {
        super(message);
    }
}
