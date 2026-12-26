package com.cheesechain.cheesechain.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Piani di abbonamento SaaS disponibili per i caseifici.
 */
@Getter
@RequiredArgsConstructor
public enum PianoSaaS {

    BASE(29, 100, "Piano Base: fino a 100 lotti/mese"),
    PRO(79, 500, "Piano Pro: fino a 500 lotti/mese e badge produttore verificato nella pagina B2C"),
    CONSORZIO(169, 2500, "Piano Consorzio: fino a 2500 lotti/mese ed export audit");

    private final int canoneMensileEur;
    private final int limiteLottiMensili;
    private final String descrizione;
}
