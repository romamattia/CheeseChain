package com.cheesechain.cheesechain.dto;

import com.cheesechain.cheesechain.model.PianoSaaS;

import java.math.BigDecimal;
import java.math.BigInteger;

/**
 * DTO con il riepilogo mensile dei lotti, utilizzo piano SaaS e stima Gas Fees (FR-U5).
 */
public record ReportMensileResponse(
        int anno,
        int mese,
        PianoSaaS pianoSaas,
        int limiteLottiMensili,
        long lottiTotaliMese,
        long lottiNotarizzati,
        long lottiPendenti,
        long lottiFalliti,
        BigDecimal percentualeUtilizzoPiano,
        BigDecimal quantitaTotaleKg,
        BigInteger totaleGasUsed,
        BigDecimal costoTotaleGasEur,
        BigDecimal costoMedioGasPerLottoEur
) {
}
