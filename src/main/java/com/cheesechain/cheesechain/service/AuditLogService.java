package com.cheesechain.cheesechain.service;

import com.cheesechain.cheesechain.dto.AuditLogResponse;
import com.cheesechain.cheesechain.exception.FunzionalitaNonInclusaException;
import com.cheesechain.cheesechain.exception.ResourceNotFoundException;
import com.cheesechain.cheesechain.model.AuditLog;
import com.cheesechain.cheesechain.model.Caseificio;
import com.cheesechain.cheesechain.model.PianoSaaS;
import com.cheesechain.cheesechain.repository.AuditLogRepository;
import com.cheesechain.cheesechain.repository.CaseificioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Servizio per la registrazione e la consultazione dei log di audit di sicurezza (FR-S6, NFR-S3).
 */
@Service
@RequiredArgsConstructor
public class AuditLogService {

    /** Fa riconoscere a Excel la codifica UTF-8. */
    private static final String BOM_UTF8 = "\uFEFF";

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

    /**
     * Esporta in CSV l'intero registro di audit del caseificio. Funzione riservata al piano CONSORZIO.
     */
    @Transactional(readOnly = true)
    public String esportaCsv(String email) {
        Caseificio caseificio = caseificioRepository.findByEmail(email.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResourceNotFoundException("Caseificio non trovato"));
        if (caseificio.getPianoSaas() != PianoSaaS.CONSORZIO) {
            throw new FunzionalitaNonInclusaException(
                    "L'export dell'audit log è incluso solo nel piano CONSORZIO (piano attuale: "
                            + caseificio.getPianoSaas() + ")");
        }

        StringBuilder csv = new StringBuilder(BOM_UTF8);
        aggiungiRiga(csv, "Timestamp", "Azione", "Esito", "Codice Lotto", "Wallet", "TxHash");
        for (AuditLog log : auditLogRepository.findByCaseificioIdOrderByTimestampDescIdDesc(caseificio.getId())) {
            aggiungiRiga(csv, log.getTimestamp().toString(), log.getAzione(), log.getEsito(),
                    log.getCodiceLotto(), log.getWalletAddress(), log.getTxHash());
        }
        return csv.toString();
    }

    private void aggiungiRiga(StringBuilder csv, String... valori) {
        csv.append(Arrays.stream(valori).map(this::cella).collect(Collectors.joining(";"))).append("\r\n");
    }

    /**
     * Racchiude il valore tra virgolette. Un testo che inizia con = + - @ sarebbe eseguito come formula
     * da Excel: l'apostrofo iniziale lo fa trattare come testo.
     */
    private String cella(String valore) {
        String testo = valore == null ? "" : valore;
        if (testo.matches("(?s)[=+\\-@\t\r].*")) {
            testo = "'" + testo;
        }
        return "\"" + testo.replace("\"", "\"\"") + "\"";
    }
}
