package com.cheesechain.cheesechain.dto;

import com.cheesechain.cheesechain.model.StatoNotarizzazione;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Risposta REST con i dati completi di un lotto e lo stato della sua notarizzazione on-chain.
 */
public record LottoResponse(
        Long id,
        String codiceLotto,
        String tipoFormaggio,
        LocalDate dataProduzione,
        BigDecimal quantitaKg,
        String note,
        String dataHashSha256,
        String txHash,
        StatoNotarizzazione stato,
        BigInteger gasUsed,
        BigDecimal gasCostEur,
        LocalDateTime createdAt,
        Long caseificioId,
        String caseificioRagioneSociale,
        String walletAddress,
        String messaggio
) {
}
