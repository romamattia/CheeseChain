package com.cheesechain.cheesechain.dto;

import com.cheesechain.cheesechain.model.PianoSaaS;
import jakarta.validation.constraints.NotNull;

/**
 * Richiesta di aggiornamento del piano SaaS del caseificio autenticato.
 */
public record UpdatePianoRequest(
        @NotNull(message = "Il piano SaaS è obbligatorio")
        PianoSaaS pianoSaas
) {
}
