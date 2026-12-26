package com.cheesechain.cheesechain.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Richiesta di nuovo tentativo di notarizzazione: anche il retry firma una transazione, quindi richiede la 2FA (NFR-S3).
 */
public record RetryLottoRequest(
        @NotBlank(message = "Il codice 2FA TOTP è obbligatorio per autorizzare la notarizzazione")
        String totpCode
) {
}
