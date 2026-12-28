package com.cheesechain.cheesechain.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Richiesta di registrazione di un nuovo caseificio B2B.
 */
public record RegisterRequest(
        @NotBlank(message = "La ragione sociale è obbligatoria")
        @Size(max = 255, message = "La ragione sociale non può superare 255 caratteri")
        String ragioneSociale,

        @NotBlank(message = "L'email è obbligatoria")
        @Email(message = "Formato email non valido")
        @Size(max = 255, message = "L'email non può superare 255 caratteri")
        String email,

        @NotBlank(message = "La password è obbligatoria")
        @Size(min = 8, max = 72, message = "La password deve contenere tra 8 e 72 caratteri") // BCrypt accetta al massimo 72 byte
        String password,

        @Size(max = 32, message = "La partita IVA non può superare 32 caratteri")
        String partitaIva,

        @Size(max = 120, message = "La località non può superare 120 caratteri")
        String localita
) {
}
