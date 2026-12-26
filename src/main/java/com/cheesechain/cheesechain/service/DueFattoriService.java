package com.cheesechain.cheesechain.service;

import com.cheesechain.cheesechain.exception.InvalidCredentialsException;
import com.cheesechain.cheesechain.exception.ResourceNotFoundException;
import com.cheesechain.cheesechain.exception.TroppiTentativiException;
import com.cheesechain.cheesechain.model.Caseificio;
import com.cheesechain.cheesechain.repository.AuditLogRepository;
import com.cheesechain.cheesechain.repository.CaseificioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.OptionalLong;

/**
 * Regole della 2FA comuni a login, creazione lotto e retry (NFR-S3):
 * ogni codice vale una sola volta e dopo 5 codici errati in 15 minuti la verifica si blocca.
 */
@Service
@RequiredArgsConstructor
public class DueFattoriService {

    public static final String LOGIN_FALLITO = "LOGIN_2FA_FAIL";
    public static final String NOTARIZZAZIONE_FALLITA = "NOTARIZE_2FA_FAIL";

    private static final int MAX_ERRORI = 5;
    private static final Duration FINESTRA_BLOCCO = Duration.ofMinutes(15);

    private final CaseificioRepository caseificioRepository;
    private final AuditLogRepository auditLogRepository;
    private final AuditLogService auditLogService;
    private final TotpService totpService;
    private final KmsService kmsService;
    private final Clock clock;

    /**
     * Verifica e consuma un codice OTP. La riga del caseificio resta bloccata fino al commit, quindi due
     * richieste contemporanee non possono usare lo stesso codice né superare il limite di tentativi.
     * noRollbackFor: quando il codice è errato l'evento di audit deve restare salvato.
     */
    @Transactional(noRollbackFor = InvalidCredentialsException.class)
    public void verificaCodice(Long caseificioId, String codice, String azioneSeErrato, String codiceLotto) {
        Caseificio caseificio = caseificioRepository.findByIdForUpdate(caseificioId)
                .orElseThrow(() -> new ResourceNotFoundException("Caseificio non trovato"));

        long erroriRecenti = auditLogRepository.countByCaseificioIdAndAzioneInAndTimestampAfter(
                caseificioId,
                List.of(LOGIN_FALLITO, NOTARIZZAZIONE_FALLITA),
                LocalDateTime.now(clock).minus(FINESTRA_BLOCCO)
        );
        if (erroriRecenti >= MAX_ERRORI) {
            throw new TroppiTentativiException(
                    "Troppi codici 2FA errati: per sicurezza la verifica è bloccata per 15 minuti");
        }

        String secret = kmsService.decryptTotpSecret(caseificio.getTotpSecret());
        OptionalLong step = totpService.trovaStep(secret, codice, clock.instant());
        if (step.isEmpty()) {
            auditLogService.registraEvento(caseificioId, azioneSeErrato, "FAILURE",
                    caseificio.getWalletAddress(), codiceLotto, null);
            throw new InvalidCredentialsException("Credenziali o codice 2FA TOTP non validi");
        }

        Long ultimoStep = caseificio.getUltimoStepTotp();
        if (ultimoStep != null && step.getAsLong() <= ultimoStep) {
            auditLogService.registraEvento(caseificioId, "OTP_GIA_USATO", "FAILURE",
                    caseificio.getWalletAddress(), codiceLotto, null);
            throw new InvalidCredentialsException(
                    "Codice 2FA TOTP già utilizzato: attendi il prossimo codice dell'app (massimo 30 secondi)");
        }
        caseificio.setUltimoStepTotp(step.getAsLong());
    }
}
