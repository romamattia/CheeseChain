package com.cheesechain.cheesechain.exception;

/**
 * Eccezione lanciata quando il nodo RPC blockchain non è raggiungibile o la transazione fallisce per errori di rete/timeout (NFR-S6).
 */
public class BlockchainUnavailableException extends RuntimeException {

    /** Hash della transazione già inviata ma non ancora confermata; null se non è partita nessuna transazione. */
    private final String txHashInviata;

    public BlockchainUnavailableException(String message) {
        this(message, null, null);
    }

    public BlockchainUnavailableException(String message, Throwable cause) {
        this(message, cause, null);
    }

    public BlockchainUnavailableException(String message, Throwable cause, String txHashInviata) {
        super(message, cause);
        this.txHashInviata = txHashInviata;
    }

    public String getTxHashInviata() {
        return txHashInviata;
    }
}
