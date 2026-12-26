package com.cheesechain.cheesechain.service;

import com.cheesechain.cheesechain.dto.CaseificioProfileResponse;
import com.cheesechain.cheesechain.dto.UpdateAnagraficaRequest;
import com.cheesechain.cheesechain.exception.PartitaIvaAlreadyExistsException;
import com.cheesechain.cheesechain.exception.ResourceNotFoundException;
import com.cheesechain.cheesechain.model.Caseificio;
import com.cheesechain.cheesechain.model.PianoSaaS;
import com.cheesechain.cheesechain.repository.CaseificioRepository;
import com.cheesechain.cheesechain.repository.LottoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.Locale;

/**
 * Servizio applicativo per la gestione del profilo e del piano SaaS del caseificio (FR-U4).
 */
@Service
@RequiredArgsConstructor
public class CaseificioService {

    private final CaseificioRepository caseificioRepository;
    private final LottoRepository lottoRepository;
    private final AuditLogService auditLogService;

    /**
     * Restituisce il profilo completo del caseificio autenticato con i consumi del mese corrente.
     */
    @Transactional(readOnly = true)
    public CaseificioProfileResponse getProfilo(String email) {
        Caseificio caseificio = findByEmailOrThrow(email);
        return buildProfileResponse(caseificio);
    }

    /**
     * Aggiorna il piano SaaS del caseificio autenticato e registra l'operazione in AuditLog.
     */
    @Transactional
    public CaseificioProfileResponse aggiornaPiano(String email, PianoSaaS nuovoPiano) {
        Caseificio caseificio = findByEmailOrThrow(email);
        caseificio.setPianoSaas(nuovoPiano);
        Caseificio saved = caseificioRepository.save(caseificio);

        auditLogService.registraEvento(
                saved.getId(),
                "PIANO_SAAS_UPDATED_" + nuovoPiano.name(),
                "SUCCESS",
                saved.getWalletAddress()
        );

        return buildProfileResponse(saved);
    }

    /**
     * Aggiorna i dati anagrafici del caseificio autenticato e registra l'operazione in AuditLog.
     * I lotti già creati conservano la copia dei dati del produttore, quindi il loro hash resta valido.
     */
    @Transactional
    public CaseificioProfileResponse aggiornaAnagrafica(String email, UpdateAnagraficaRequest request) {
        Caseificio caseificio = findByEmailOrThrow(email);
        String partitaIva = trimToNull(request.partitaIva());
        if (partitaIva != null
                && caseificioRepository.existsByPartitaIvaAndIdNot(partitaIva, caseificio.getId())) {
            throw new PartitaIvaAlreadyExistsException("La partita IVA indicata appartiene già a un altro caseificio");
        }

        caseificio.setRagioneSociale(request.ragioneSociale().trim());
        caseificio.setLocalita(trimToNull(request.localita()));
        caseificio.setPartitaIva(partitaIva);
        Caseificio saved = caseificioRepository.save(caseificio);

        auditLogService.registraEvento(saved.getId(), "ANAGRAFICA_UPDATED", "SUCCESS", saved.getWalletAddress());

        return buildProfileResponse(saved);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private Caseificio findByEmailOrThrow(String email) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        return caseificioRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Caseificio non trovato"));
    }

    private CaseificioProfileResponse buildProfileResponse(Caseificio caseificio) {
        YearMonth meseCorrente = YearMonth.now();
        LocalDateTime inizioMese = meseCorrente.atDay(1).atStartOfDay();
        LocalDateTime fineMese = meseCorrente.atEndOfMonth().atTime(LocalTime.MAX);

        long lottiMeseCorrente = lottoRepository.countByCaseificioIdAndCreatedAtBetween(
                caseificio.getId(),
                inizioMese,
                fineMese
        );

        PianoSaaS piano = caseificio.getPianoSaas();
        return new CaseificioProfileResponse(
                caseificio.getId(),
                caseificio.getRagioneSociale(),
                caseificio.getEmail(),
                caseificio.getPartitaIva(),
                caseificio.getLocalita(),
                caseificio.getWalletAddress(),
                piano,
                piano.getCanoneMensileEur(),
                piano.getLimiteLottiMensili(),
                lottiMeseCorrente,
                caseificio.isTotpEnabled(),
                caseificio.getCreatedAt()
        );
    }
}
