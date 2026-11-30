package com.cheesechain.cheesechain.service;

import com.cheesechain.cheesechain.contract.CheeseChainRegistryContract.NotarizzazioneOnChainResult;
import com.cheesechain.cheesechain.dto.CreateLottoRequest;
import com.cheesechain.cheesechain.dto.LottoResponse;
import com.cheesechain.cheesechain.exception.BlockchainUnavailableException;
import com.cheesechain.cheesechain.exception.DuplicateLottoException;
import com.cheesechain.cheesechain.exception.InvalidCredentialsException;
import com.cheesechain.cheesechain.exception.PianoLimitExceededException;
import com.cheesechain.cheesechain.exception.ResourceNotFoundException;
import com.cheesechain.cheesechain.model.Caseificio;
import com.cheesechain.cheesechain.model.Lotto;
import com.cheesechain.cheesechain.model.PianoSaaS;
import com.cheesechain.cheesechain.model.StatoNotarizzazione;
import com.cheesechain.cheesechain.repository.CaseificioRepository;
import com.cheesechain.cheesechain.repository.LottoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;

/**
 * Servizio applicativo per la gestione dei lotti caseari, verifica non-ripudio 2FA,
 * notarizzazione on-chain con resilienza RPC e generazione QR Code (FR-U2, FR-S1-FR-S4, NFR-S3, NFR-S6).
 */
@Service
@RequiredArgsConstructor
public class LottoService {

    private final LottoRepository lottoRepository;
    private final CaseificioRepository caseificioRepository;
    private final TotpService totpService;
    private final HashService hashService;
    private final BlockchainService blockchainService;
    private final QrCodeService qrCodeService;
    private final AuditLogService auditLogService;

    /**
     * Restituisce i lotti del caseificio autenticato ordinati dal più recente,
     * con eventuale filtro case-insensitive su codiceLotto o tipoFormaggio.
     */
    @Transactional(readOnly = true)
    public List<LottoResponse> getLotti(String email, String query) {
        Caseificio caseificio = findCaseificioByEmail(email);
        List<Lotto> lotti = (query == null || query.isBlank())
                ? lottoRepository.findByCaseificioIdOrderByCreatedAtDescIdDesc(caseificio.getId())
                : lottoRepository.searchByCaseificioId(caseificio.getId(), query.trim());

        return lotti.stream()
                .map(lotto -> toResponse(lotto, caseificio, null))
                .toList();
    }

    /**
     * Valida 2FA e soglia piano SaaS, calcola SHA-256, persiste il lotto su PostgreSQL
     * in stato PENDING_ONCHAIN e tenta la notarizzazione su blockchain.
     * Nota: non usa @Transactional globale per preservare sia il salvataggio del lotto sia l'AuditLog
     * in caso di fallimento 2FA (401) o nodo RPC non raggiungibile (202 PENDING_ONCHAIN).
     */
    public LottoOperationResult creaLotto(String email, CreateLottoRequest request) {
        Caseificio caseificio = findCaseificioByEmail(email);
        String codiceLotto = request.codiceLotto().trim();
        String tipoFormaggio = request.tipoFormaggio().trim();
        String noteNormalizzate = trimToNull(request.note());

        // 1. Verifica non-ripudio 2FA (NFR-S3)
        if (!totpService.verifyCode(caseificio.getTotpSecret(), request.totpCode())) {
            auditLogService.registraEvento(
                    caseificio.getId(),
                    "NOTARIZE_2FA_FAIL",
                    "FAILURE",
                    caseificio.getWalletAddress(),
                    codiceLotto,
                    null
            );
            throw new InvalidCredentialsException("Codice 2FA TOTP non valido per la notarizzazione del lotto");
        }

        // 2. Verifica soglia mensile piano SaaS
        verificaSogliaMensilePiano(caseificio);

        // 3. Verifica unicità codiceLotto
        if (lottoRepository.existsByCodiceLotto(codiceLotto)) {
            throw new DuplicateLottoException("Esiste già un lotto registrato con codice: " + codiceLotto);
        }

        // 4. Calcolo SHA-256 deterministico e persistenza preventiva PENDING_ONCHAIN (NFR-S6)
        Lotto lotto = Lotto.builder()
                .codiceLotto(codiceLotto)
                .tipoFormaggio(tipoFormaggio)
                .dataProduzione(request.dataProduzione())
                .quantitaKg(request.quantitaKg())
                .note(noteNormalizzate)
                .stato(StatoNotarizzazione.PENDING_ONCHAIN)
                .caseificio(caseificio)
                .build();
        lotto.setDataHashSha256(hashService.calcolaHashLotto(lotto));

        Lotto savedLotto = lottoRepository.save(lotto);

        // 5. Invocazione Blockchain con gestione resilienza RPC
        try {
            NotarizzazioneOnChainResult onChain = blockchainService.registraLottoOnChain(
                    savedLotto.getCodiceLotto(),
                    savedLotto.getDataHashSha256(),
                    caseificio.getEncryptedPrivateKey()
            );

            savedLotto.setTxHash(onChain.txHash());
            savedLotto.setGasUsed(onChain.gasUsed());
            savedLotto.setGasCostEur(onChain.gasCostEur());
            savedLotto.setStato(StatoNotarizzazione.NOTARIZED);
            Lotto notarizedLotto = lottoRepository.save(savedLotto);

            auditLogService.registraEvento(
                    caseificio.getId(),
                    "NOTARIZE_AUTHORIZED",
                    "SUCCESS",
                    caseificio.getWalletAddress(),
                    notarizedLotto.getCodiceLotto(),
                    notarizedLotto.getTxHash()
            );

            return new LottoOperationResult(
                    toResponse(notarizedLotto, caseificio, "Lotto notarizzato con successo su blockchain"),
                    HttpStatus.CREATED
            );
        } catch (BlockchainUnavailableException ex) {
            auditLogService.registraEvento(
                    caseificio.getId(),
                    "NOTARIZE_PENDING_RPC",
                    "FAILURE",
                    caseificio.getWalletAddress(),
                    savedLotto.getCodiceLotto(),
                    null
            );

            return new LottoOperationResult(
                    toResponse(
                            savedLotto,
                            caseificio,
                            "Lotto salvato su database in stato PENDING_ONCHAIN: nodo blockchain temporaneamente non disponibile. È possibile riprovare con l'operazione di retry."
                    ),
                    HttpStatus.ACCEPTED
            );
        }
    }

    /**
     * Ritenta la notarizzazione on-chain di un lotto in stato PENDING_ONCHAIN o FAILED
     * appartenente al caseificio autenticato.
     */
    public LottoOperationResult retryNotarizzazione(String email, String codiceLotto) {
        Caseificio caseificio = findCaseificioByEmail(email);
        Lotto lotto = findOwnedLottoOrThrow(codiceLotto, caseificio.getId());

        if (lotto.getStato() != StatoNotarizzazione.PENDING_ONCHAIN
                && lotto.getStato() != StatoNotarizzazione.FAILED) {
            throw new IllegalArgumentException(
                    "Il lotto " + lotto.getCodiceLotto() + " non è idoneo al retry (stato attuale: " + lotto.getStato() + ")"
            );
        }

        try {
            NotarizzazioneOnChainResult onChain = blockchainService.registraLottoOnChain(
                    lotto.getCodiceLotto(),
                    lotto.getDataHashSha256(),
                    caseificio.getEncryptedPrivateKey()
            );

            lotto.setTxHash(onChain.txHash());
            lotto.setGasUsed(onChain.gasUsed());
            lotto.setGasCostEur(onChain.gasCostEur());
            lotto.setStato(StatoNotarizzazione.NOTARIZED);
            Lotto updatedLotto = lottoRepository.save(lotto);

            auditLogService.registraEvento(
                    caseificio.getId(),
                    "NOTARIZE_RETRY",
                    "SUCCESS",
                    caseificio.getWalletAddress(),
                    updatedLotto.getCodiceLotto(),
                    updatedLotto.getTxHash()
            );

            return new LottoOperationResult(
                    toResponse(updatedLotto, caseificio, "Notarizzazione completata con successo dopo retry"),
                    HttpStatus.OK
            );
        } catch (BlockchainUnavailableException ex) {
            auditLogService.registraEvento(
                    caseificio.getId(),
                    "NOTARIZE_RETRY",
                    "FAILURE",
                    caseificio.getWalletAddress(),
                    lotto.getCodiceLotto(),
                    null
            );

            return new LottoOperationResult(
                    toResponse(
                            lotto,
                            caseificio,
                            "Nodo blockchain ancora non disponibile: il lotto rimane in stato PENDING_ONCHAIN per un nuovo retry."
                    ),
                    HttpStatus.ACCEPTED
            );
        }
    }

    /**
     * Genera l'immagine PNG del QR Code per un lotto appartenente al caseificio autenticato.
     */
    @Transactional(readOnly = true)
    public byte[] generaQrCode(String email, String codiceLotto) {
        Caseificio caseificio = findCaseificioByEmail(email);
        Lotto lotto = findOwnedLottoOrThrow(codiceLotto, caseificio.getId());
        return qrCodeService.generateQrCodePng(lotto.getCodiceLotto());
    }

    private void verificaSogliaMensilePiano(Caseificio caseificio) {
        YearMonth meseCorrente = YearMonth.now();
        LocalDateTime inizioMese = meseCorrente.atDay(1).atStartOfDay();
        LocalDateTime fineMese = meseCorrente.atEndOfMonth().atTime(LocalTime.MAX);

        long lottiMeseCorrente = lottoRepository.countByCaseificioIdAndCreatedAtBetween(
                caseificio.getId(),
                inizioMese,
                fineMese
        );

        PianoSaaS piano = caseificio.getPianoSaas();
        if (lottiMeseCorrente >= piano.getLimiteLottiMensili()) {
            throw new PianoLimitExceededException(
                    "Hai raggiunto il limite mensile di " + piano.getLimiteLottiMensili()
                            + " lotti previsto dal piano " + piano.name()
                            + ". Aggiorna il piano SaaS per notarizzare nuovi lotti."
            );
        }
    }

    private Caseificio findCaseificioByEmail(String email) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        return caseificioRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Caseificio non trovato"));
    }

    private Lotto findOwnedLottoOrThrow(String codiceLotto, Long caseificioId) {
        if (codiceLotto == null || codiceLotto.isBlank()) {
            throw new ResourceNotFoundException("Lotto non trovato");
        }
        return lottoRepository.findByCodiceLottoAndCaseificioId(codiceLotto.trim(), caseificioId)
                .orElseThrow(() -> new ResourceNotFoundException("Lotto non trovato: " + codiceLotto));
    }

    private LottoResponse toResponse(Lotto lotto, Caseificio caseificio, String messaggio) {
        return new LottoResponse(
                lotto.getId(),
                lotto.getCodiceLotto(),
                lotto.getTipoFormaggio(),
                lotto.getDataProduzione(),
                lotto.getQuantitaKg(),
                lotto.getNote(),
                lotto.getDataHashSha256(),
                lotto.getTxHash(),
                lotto.getStato(),
                lotto.getGasUsed(),
                lotto.getGasCostEur(),
                lotto.getCreatedAt(),
                caseificio.getId(),
                caseificio.getRagioneSociale(),
                caseificio.getWalletAddress(),
                messaggio
        );
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /**
     * Risultato di creazione o retry con stato HTTP appropriato (201, 200 o 202 Accepted).
     */
    public record LottoOperationResult(LottoResponse response, HttpStatus status) {
    }
}
