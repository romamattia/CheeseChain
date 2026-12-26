package com.cheesechain.cheesechain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Richiesta di aggiornamento dei dati anagrafici del caseificio autenticato (FR-U4).
 */
public record UpdateAnagraficaRequest(
        @NotBlank(message = "La ragione sociale è obbligatoria")
        @Size(max = 255, message = "La ragione sociale non può superare 255 caratteri")
        String ragioneSociale,

        @Size(max = 120, message = "La località non può superare 120 caratteri")
        String localita,

        @Size(max = 32, message = "La partita IVA non può superare 32 caratteri")
        String partitaIva
) {
}
