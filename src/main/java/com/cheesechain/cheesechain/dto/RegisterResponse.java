package com.cheesechain.cheesechain.dto;

import com.cheesechain.cheesechain.model.PianoSaaS;

/**
 * Risposta alla registrazione del caseificio con wallet pubblico e configurazione iniziale 2FA TOTP.
 * Non espone mai password né chiavi private.
 */
public record RegisterResponse(
        Long id,
        String ragioneSociale,
        String email,
        String partitaIva,
        String localita,
        PianoSaaS pianoSaas,
        String walletAddress,
        String totpSecret,
        String totpUri,
        String totpQrBase64
) {
}
