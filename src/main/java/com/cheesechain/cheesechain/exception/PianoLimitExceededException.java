package com.cheesechain.cheesechain.exception;

/**
 * Eccezione sollevata quando il caseificio supera la soglia mensile prevista dal proprio piano SaaS.
 */
public class PianoLimitExceededException extends RuntimeException {

    public PianoLimitExceededException(String message) {
        super(message);
    }
}
