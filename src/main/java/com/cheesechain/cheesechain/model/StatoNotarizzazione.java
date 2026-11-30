package com.cheesechain.cheesechain.model;

/**
 * Stato del processo di notarizzazione on-chain di un lotto.
 */
public enum StatoNotarizzazione {
    /** Salvato su PostgreSQL, in attesa di invio o retry verso il nodo RPC. */
    PENDING_ONCHAIN,
    /** Transazione confermata on-chain con txHash registrato. */
    NOTARIZED,
    /** Errore definitivo dopo i tentativi di retry. */
    FAILED
}
