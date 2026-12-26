package com.cheesechain.cheesechain.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Richiesta di creazione e notarizzazione di un nuovo lotto caseario (FR-U2, NFR-S3).
 */
public record CreateLottoRequest(
        @NotBlank(message = "Il codice lotto è obbligatorio")
        @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9._-]{0,63}",
                message = "Il codice lotto ammette al massimo 64 caratteri tra lettere, cifre, punto, trattino e underscore, e inizia con una lettera o una cifra")
        String codiceLotto,

        @NotBlank(message = "Il tipo di formaggio è obbligatorio")
        @Size(max = 120, message = "Il tipo di formaggio non può superare 120 caratteri")
        String tipoFormaggio,

        @NotNull(message = "La data di produzione è obbligatoria")
        @PastOrPresent(message = "La data di produzione non può essere futura")
        LocalDate dataProduzione,

        @NotNull(message = "La quantità in kg è obbligatoria")
        @Positive(message = "La quantità in kg deve essere maggiore di zero")
        @Digits(integer = 10, fraction = 2, message = "La quantità in kg ammette al massimo 10 cifre intere e 2 decimali")
        BigDecimal quantitaKg,

        @Size(max = 1000, message = "Le note non possono superare 1000 caratteri")
        String note,

        @NotBlank(message = "Il codice 2FA TOTP è obbligatorio per autorizzare la notarizzazione")
        String totpCode
) {
}
