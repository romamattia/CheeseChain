package com.cheesechain.cheesechain.service;

import com.cheesechain.cheesechain.dto.AuditLogResponse;
import com.cheesechain.cheesechain.exception.ResourceNotFoundException;
import com.cheesechain.cheesechain.model.AuditLog;
import com.cheesechain.cheesechain.model.Caseificio;
import com.cheesechain.cheesechain.repository.AuditLogRepository;
import com.cheesechain.cheesechain.repository.CaseificioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * Servizio per la registrazione e la consultazione dei log di audit di sicurezza (FR-S6, NFR-S3).
 */
@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final CaseificioRepository caseificioRepository;

    /**
     * Registra un evento di sicurezza o operazione critica su AuditLog.
     */
    @Transactional
    public void registraEvento(Long caseificioId, String azione, String esito, String walletAddress) {
        registraEvento(caseificioId, azione, esito, walletAddress, null, null);
    }

    /**
     * Registra un evento di audit completo (incluso codice lotto e txHash se presenti).
     */
    @Transactional
    public void registraEvento(Long caseificioId,
                               String azione,
                               String esito,
                               String walletAddress,
                               String codiceLotto,
                               String txHash) {
        AuditLog log = AuditLog.builder()
                .caseificioId(caseificioId)
                .azione(azione)
                .esito(esito)
                .walletAddress(walletAddress)
                .codiceLotto(codiceLotto)
                .txHash(txHash)
                .build();
        auditLogRepository.save(log);
    }

    /**
     * Restituisce i log di audit del caseificio autenticato ordinati dal più recente.
     */
    @Transactional(readOnly = true)
    public List<AuditLogResponse> getAuditByEmail(String email) {
        Caseificio caseificio = caseificioRepository.findByEmail(email.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResourceNotFoundException("Caseificio non trovato"));

        return auditLogRepository.findByCaseificioIdOrderByTimestampDescIdDesc(caseificio.getId())
                .stream()
                .map(log -> new AuditLogResponse(
                        log.getId(),
                        log.getCaseificioId(),
                        log.getCodiceLotto(),
                        log.getAzione(),
                        log.getEsito(),
                        log.getWalletAddress(),
                        log.getTxHash(),
                        log.getTimestamp()
                ))
                .toList();
    }
}
