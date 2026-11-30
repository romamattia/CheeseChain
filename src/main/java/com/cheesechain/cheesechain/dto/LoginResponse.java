package com.cheesechain.cheesechain.dto;

import com.cheesechain.cheesechain.model.PianoSaaS;

/**
 * Risposta al login B2B contenente il token JWT e i dati principali del caseificio.
 */
public record LoginResponse(
        String token,
        String tokenType,
        long expiresInMs,
        Long caseificioId,
        String ragioneSociale,
        String email,
        String walletAddress,
        PianoSaaS pianoSaas
) {
}
