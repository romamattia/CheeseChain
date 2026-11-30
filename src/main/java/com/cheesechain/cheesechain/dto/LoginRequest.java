package com.cheesechain.cheesechain.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Richiesta di login B2B con credenziali e codice 2FA TOTP.
 */
public record LoginRequest(
        @NotBlank(message = "L'email è obbligatoria")
        @Email(message = "Formato email non valido")
        String email,

        @NotBlank(message = "La password è obbligatoria")
        String password,

        @NotBlank(message = "Il codice 2FA TOTP è obbligatorio")
        String totpCode
) {
}
