package com.cheesechain.cheesechain.service;

import com.cheesechain.cheesechain.contract.CheeseChainRegistryContract.OnChainLottoRecord;
import com.cheesechain.cheesechain.dto.CreateLottoRequest;
import com.cheesechain.cheesechain.dto.LottoResponse;
import com.cheesechain.cheesechain.exception.BlockchainUnavailableException;
import com.cheesechain.cheesechain.exception.DuplicateLottoException;
import com.cheesechain.cheesechain.exception.LottoNonNotarizzatoException;
import com.cheesechain.cheesechain.exception.PianoLimitExceededException;
import com.cheesechain.cheesechain.exception.ResourceNotFoundException;
import com.cheesechain.cheesechain.model.Caseificio;
import com.cheesechain.cheesechain.model.Lotto;
import com.cheesechain.cheesechain.model.PianoSaaS;
import com.cheesechain.cheesechain.model.StatoNotarizzazione;
import com.cheesechain.cheesechain.repository.CaseificioRepository;
import com.cheesechain.cheesechain.repository.LottoRepository;
import com.cheesechain.cheesechain.service.BlockchainService.NotarizzazioneOnChainResult;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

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
    private final DueFattoriService dueFattoriService;
    private final HashService hashService;
    private final BlockchainService blockchainService;
    private final QrCodeService qrCodeService;
    private final AuditLogService auditLogService;
    private final TransactionTemplate transactionTemplate;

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

        // 1. Verifica non-ripudio 2FA (NFR-S3)
        dueFattoriService.verificaCodice(
                caseificio.getId(), request.totpCode(), DueFattoriService.NOTARIZZAZIONE_FALLITA, request.codiceLotto());

        // 2. Transazione breve: quota, unicità, hash e salvataggio. Finisce prima della chiamata alla blockchain.
        Lotto savedLotto = salvaInAttesa(caseificio.getId(), request);

        // 3. Notarizzazione on-chain con gestione resilienza RPC
        return notarizza(caseificio, savedLotto, "NOTARIZE_AUTHORIZED", HttpStatus.CREATED);
    }

    /**
     * Salva il lotto in stato PENDING_ONCHAIN (NFR-S6). La riga del caseificio resta bloccata fino al commit:
     * due richieste contemporanee dello stesso caseificio non possono superare insieme la soglia del piano.
     */
    private Lotto salvaInAttesa(Long caseificioId, CreateLottoRequest request) {
        try {
            return transactionTemplate.execute(status -> {
                Caseificio caseificio = caseificioRepository.findByIdForUpdate(caseificioId)
                        .orElseThrow(() -> new ResourceNotFoundException("Caseificio non trovato"));
                verificaSogliaMensilePiano(caseificio);

                if (lottoRepository.existsByCodiceLotto(request.codiceLotto())) {
                    throw codiceDuplicato(request.codiceLotto());
                }

                Lotto lotto = Lotto.builder()
                        .codiceLotto(request.codiceLotto())
                        .tipoFormaggio(request.tipoFormaggio().trim())
                        .dataProduzione(request.dataProduzione())
                        .quantitaKg(request.quantitaKg())
                        .note(trimToNull(request.note()))
                        .produttoreRagioneSociale(caseificio.getRagioneSociale())
                        .produttoreLocalita(caseificio.getLocalita())
                        .stato(StatoNotarizzazione.PENDING_ONCHAIN)
                        .caseificio(caseificio)
                        .build();
                lotto.setDataHashSha256(hashService.calcolaHashLotto(lotto));
                return lottoRepository.saveAndFlush(lotto);
            });
        } catch (DataIntegrityViolationException ex) {
            // Un altro caseificio ha salvato lo stesso codice nello stesso istante: decide il vincolo UNIQUE
            throw codiceDuplicato(request.codiceLotto());
        }
    }

    private DuplicateLottoException codiceDuplicato(String codiceLotto) {
        return new DuplicateLottoException("Esiste già un lotto registrato con codice: " + codiceLotto);
    }

    /**
     * Ritenta la notarizzazione on-chain di un lotto in stato PENDING_ONCHAIN o FAILED
     * appartenente al caseificio autenticato. Firma una transazione, quindi richiede la 2FA.
     */
    public LottoOperationResult retryNotarizzazione(String email, String codiceLotto, String totpCode) {
        Caseificio caseificio = findCaseificioByEmail(email);
        Lotto lotto = findOwnedLottoOrThrow(codiceLotto, caseificio.getId());

        if (lotto.getStato() == StatoNotarizzazione.NOTARIZED) {
            throw new IllegalArgumentException("Il lotto " + lotto.getCodiceLotto() + " è già notarizzato");
        }

        dueFattoriService.verificaCodice(
                caseificio.getId(), totpCode, DueFattoriService.NOTARIZZAZIONE_FALLITA, lotto.getCodiceLotto());
        return notarizza(caseificio, lotto, "NOTARIZE_RETRY", HttpStatus.OK);
    }

    /**
     * Allinea il lotto alla blockchain. Prima di inviare legge il registro on-chain, perché un tentativo
     * precedente può essere stato confermato dopo il timeout:
     * record con lo stesso hash = già notarizzato; record diverso = conflitto definitivo; nessun record = invio.
     */
    private LottoOperationResult notarizza(Caseificio caseificio,
                                           Lotto lotto,
                                           String azioneAudit,
                                           HttpStatus statusSuccesso) {
        try {
            OnChainLottoRecord esistente =
                    blockchainService.getLottoHash(caseificio.getWalletAddress(), lotto.getCodiceLotto());

            if (esistente.exists()) {
                boolean stessoLotto = lotto.getDataHashSha256().equalsIgnoreCase(esistente.hashDati())
                        && caseificio.getWalletAddress().equalsIgnoreCase(esistente.produttore());
                return stessoLotto
                        ? completa(caseificio, lotto, blockchainService.recuperaNotarizzazione(lotto.getTxHash()),
                                azioneAudit, HttpStatus.OK, "Il lotto risultava già notarizzato su blockchain: stato aggiornato")
                        : segnaFallito(caseificio, lotto, azioneAudit);
            }

            if (blockchainService.isTransazioneInCoda(lotto.getTxHash())) {
                return restaInAttesa(caseificio, lotto,
                        "La transazione è già stata inviata ed è in attesa di conferma sulla blockchain: riprova tra poco.");
            }

            NotarizzazioneOnChainResult esito = blockchainService.registraLottoOnChain(
                    lotto.getCodiceLotto(),
                    lotto.getDataHashSha256(),
                    caseificio.getEncryptedPrivateKey()
            );
            return completa(caseificio, lotto, esito, azioneAudit, statusSuccesso,
                    "Lotto notarizzato con successo su blockchain");
        } catch (BlockchainUnavailableException ex) {
            if (ex.getTxHashInviata() != null) {
                lotto.setTxHash(ex.getTxHashInviata());
                lottoRepository.save(lotto);
            }
            return restaInAttesa(caseificio, lotto,
                    "Lotto salvato su database in stato PENDING_ONCHAIN: conferma dalla blockchain non ricevuta. È possibile riprovare con l'operazione di retry.");
        }
    }

    private LottoOperationResult completa(Caseificio caseificio,
                                          Lotto lotto,
                                          NotarizzazioneOnChainResult esito,
                                          String azioneAudit,
                                          HttpStatus status,
                                          String messaggio) {
        lotto.setTxHash(esito.txHash());
        lotto.setGasUsed(esito.gasUsed());
        lotto.setGasCostEur(esito.gasCostEur());
        lotto.setStato(StatoNotarizzazione.NOTARIZED);
        Lotto salvato = lottoRepository.save(lotto);
        registraAudit(caseificio, salvato, azioneAudit, "SUCCESS");
        return new LottoOperationResult(toResponse(salvato, caseificio, messaggio), status);
    }

    private LottoOperationResult segnaFallito(Caseificio caseificio, Lotto lotto, String azioneAudit) {
        lotto.setStato(StatoNotarizzazione.FAILED);
        Lotto salvato = lottoRepository.save(lotto);
        registraAudit(caseificio, salvato, azioneAudit, "FAILURE");
        return new LottoOperationResult(
                toResponse(salvato, caseificio,
                        "Su blockchain esiste già un record diverso per questo codice lotto: notarizzazione fallita in modo definitivo."),
                HttpStatus.CONFLICT
        );
    }

    private LottoOperationResult restaInAttesa(Caseificio caseificio, Lotto lotto, String messaggio) {
        registraAudit(caseificio, lotto, "NOTARIZE_PENDING_RPC", "FAILURE");
        return new LottoOperationResult(toResponse(lotto, caseificio, messaggio), HttpStatus.ACCEPTED);
    }

    private void registraAudit(Caseificio caseificio, Lotto lotto, String azione, String esito) {
        auditLogService.registraEvento(caseificio.getId(), azione, esito,
                caseificio.getWalletAddress(), lotto.getCodiceLotto(), lotto.getTxHash());
    }

    /**
     * Genera l'immagine PNG del QR Code per un lotto notarizzato appartenente al caseificio autenticato.
     */
    @Transactional(readOnly = true)
    public byte[] generaQrCode(String email, String codiceLotto) {
        Caseificio caseificio = findCaseificioByEmail(email);
        Lotto lotto = findOwnedLottoOrThrow(codiceLotto, caseificio.getId());
        if (lotto.getStato() != StatoNotarizzazione.NOTARIZED) {
            throw new LottoNonNotarizzatoException(
                    "Il QR Code è disponibile solo dopo la conferma on-chain del lotto " + lotto.getCodiceLotto());
        }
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
