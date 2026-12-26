package com.cheesechain.cheesechain.dto;

import com.cheesechain.cheesechain.model.PianoSaaS;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Risposta REST pubblica B2C per la verifica matematica dell'autenticità di un lotto (FR-U3, FR-S5).
 * Espone esclusivamente dati pubblici del lotto e del caseificio produttore, mai segreti o credenziali.
 * canonicalString è il testo esatto su cui si calcola lo SHA-256: chiunque può rifare il calcolo da sé.
 */
public record VerificaPubblicaResponse(
        boolean autentico,
        String statoVerifica,
        String messaggio,
        String codiceLotto,
        String tipoFormaggio,
        LocalDate dataProduzione,
        BigDecimal quantitaKg,
        String note,
        String ragioneSociale,
        String localita,
        PianoSaaS pianoSaas,
        String walletAddress,
        String canonicalString,
        String hashDbRicalcolato,
        String hashOnChain,
        String txHash,
        Instant timestampOnChain,
        String produttoreOnChain,
        String networkMode,
        String explorerTxUrl
) {
}
