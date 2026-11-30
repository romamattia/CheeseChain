package com.cheesechain.cheesechain.dto;

import java.time.LocalDateTime;

/**
 * DTO di sola lettura per la consultazione dei log di audit di sicurezza.
 */
public record AuditLogResponse(
        Long id,
        Long caseificioId,
        String codiceLotto,
        String azione,
        String esito,
        String walletAddress,
        String txHash,
        LocalDateTime timestamp
) {
}
