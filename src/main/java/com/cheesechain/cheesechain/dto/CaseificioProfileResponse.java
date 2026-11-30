package com.cheesechain.cheesechain.dto;

import com.cheesechain.cheesechain.model.PianoSaaS;

import java.time.LocalDateTime;

/**
 * DTO con il profilo del caseificio autenticato, piano SaaS e utilizzo mensile lotti.
 */
public record CaseificioProfileResponse(
        Long id,
        String ragioneSociale,
        String email,
        String partitaIva,
        String localita,
        String walletAddress,
        PianoSaaS pianoSaas,
        int canoneMensileEur,
        int limiteLottiMensili,
        long lottiMeseCorrente,
        boolean totpEnabled,
        LocalDateTime createdAt
) {
}
