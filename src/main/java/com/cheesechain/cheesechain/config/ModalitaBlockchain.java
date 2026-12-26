package com.cheesechain.cheesechain.config;

/**
 * Modalità operativa della blockchain. Un valore diverso in configurazione blocca l'avvio dell'applicazione.
 */
public enum ModalitaBlockchain {
    /** Registro simulato in memoria, solo per demo e sviluppo: si azzera a ogni riavvio. */
    MOCK,
    /** Smart contract su nodo EVM (Ganache o Testnet). */
    REAL
}
