package com.cheesechain.cheesechain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Richiesta di creazione e notarizzazione di un nuovo lotto caseario (FR-U2, NFR-S3).
 */
public record CreateLottoRequest(
        @NotBlank(message = "Il codice lotto è obbligatorio")
        @Size(max = 64, message = "Il codice lotto non può superare 64 caratteri")
        String codiceLotto,

        @NotBlank(message = "Il tipo di formaggio è obbligatorio")
        @Size(max = 120, message = "Il tipo di formaggio non può superare 120 caratteri")
        String tipoFormaggio,

        @NotNull(message = "La data di produzione è obbligatoria")
        LocalDate dataProduzione,

        @NotNull(message = "La quantità in kg è obbligatoria")
        @Positive(message = "La quantità in kg deve essere maggiore di zero")
        Double quantitaKg,

        @Size(max = 1000, message = "Le note non possono superare 1000 caratteri")
        String note,

        @NotBlank(message = "Il codice 2FA TOTP è obbligatorio per autorizzare la notarizzazione")
        String totpCode
) {
}
