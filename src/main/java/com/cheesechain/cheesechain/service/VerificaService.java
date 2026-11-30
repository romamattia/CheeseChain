package com.cheesechain.cheesechain.service;

import com.cheesechain.cheesechain.config.BlockchainProperties;
import com.cheesechain.cheesechain.contract.CheeseChainRegistryContract.OnChainLottoRecord;
import com.cheesechain.cheesechain.dto.VerificaPubblicaResponse;
import com.cheesechain.cheesechain.exception.BlockchainUnavailableException;
import com.cheesechain.cheesechain.exception.ResourceNotFoundException;
import com.cheesechain.cheesechain.model.Caseificio;
import com.cheesechain.cheesechain.model.Lotto;
import com.cheesechain.cheesechain.model.StatoNotarizzazione;
import com.cheesechain.cheesechain.repository.LottoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigInteger;
import java.time.Instant;

/**
 * Servizio pubblico B2C per la verifica matematica tra impronta SHA-256 ricalcolata dal DB
 * e impronta immutabile depositata sullo smart contract CheeseChainRegistry (FR-S5).
 */
@Service
@RequiredArgsConstructor
public class VerificaService {

    public static final String STATO_AUTHENTIC = "AUTHENTIC";
    public static final String STATO_TAMPERED = "TAMPERED";
    public static final String STATO_PENDING = "PENDING";
    public static final String STATO_RPC_UNAVAILABLE = "RPC_UNAVAILABLE";

    private final LottoRepository lottoRepository;
    private final HashService hashService;
    private final BlockchainService blockchainService;
    private final BlockchainProperties blockchainProperties;

    /**
     * Esegue la verifica crittografica pubblica di un lotto dato il suo codice univoco.
     */
    public VerificaPubblicaResponse verificaLotto(String codiceLotto) {
        if (codiceLotto == null || codiceLotto.isBlank()) {
            throw new ResourceNotFoundException("Codice lotto non valido o mancante");
        }
        String codiceNormalizzato = codiceLotto.trim();

        Lotto lotto = lottoRepository.findWithCaseificioByCodiceLotto(codiceNormalizzato)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Nessun certificato trovato per il codice lotto: " + codiceNormalizzato
                ));

        Caseificio caseificio = lotto.getCaseificio();
        String hashDbRicalcolato = hashService.calcolaHashLotto(lotto);
        String networkMode = blockchainProperties.isRealMode() ? "real" : "mock";

        if (lotto.getStato() == StatoNotarizzazione.PENDING_ONCHAIN
                || lotto.getStato() == StatoNotarizzazione.FAILED) {
            return buildResponse(
                    false,
                    STATO_PENDING,
                    "La notarizzazione on-chain di questo lotto è in attesa di conferma sulla blockchain.",
                    lotto,
                    caseificio,
                    hashDbRicalcolato,
                    null,
                    null,
                    null,
                    networkMode,
                    null
            );
        }

        String explorerTxUrl = buildExplorerTxUrl(lotto.getTxHash());

        try {
            OnChainLottoRecord onChain = blockchainService.getLottoHash(codiceNormalizzato);

            if (!onChain.exists()) {
                return buildResponse(
                        false,
                        STATO_TAMPERED,
                        "ATTENZIONE: Il lotto risulta notarizzato sul database ma non è presente alcun record sullo smart contract blockchain.",
                        lotto,
                        caseificio,
                        hashDbRicalcolato,
                        null,
                        null,
                        null,
                        networkMode,
                        explorerTxUrl
                );
            }

            Instant timestampOnChain = toInstantOrNull(onChain.timestamp());
            boolean hashCoincide = hashDbRicalcolato.equalsIgnoreCase(onChain.hashDati());

            if (hashCoincide) {
                return buildResponse(
                        true,
                        STATO_AUTHENTIC,
                        "Prodotto autentico e certificato: l'impronta SHA-256 calcolata dai dati corrisponde esattamente a quella immutabile su blockchain.",
                        lotto,
                        caseificio,
                        hashDbRicalcolato,
                        onChain.hashDati(),
                        timestampOnChain,
                        onChain.produttore(),
                        networkMode,
                        explorerTxUrl
                );
            }

            return buildResponse(
                    false,
                    STATO_TAMPERED,
                    "ATTENZIONE: Manomissione o discrepanza rilevata! L'impronta SHA-256 ricalcolata dal database non corrisponde all'hash immutabile registrato su blockchain.",
                    lotto,
                    caseificio,
                    hashDbRicalcolato,
                    onChain.hashDati(),
                    timestampOnChain,
                    onChain.produttore(),
                    networkMode,
                    explorerTxUrl
            );
        } catch (BlockchainUnavailableException ex) {
            return buildResponse(
                    false,
                    STATO_RPC_UNAVAILABLE,
                    "Nodo blockchain temporaneamente non raggiungibile in lettura: impossibile completare la verifica crittografica on-chain in questo momento.",
                    lotto,
                    caseificio,
                    hashDbRicalcolato,
                    null,
                    null,
                    null,
                    networkMode,
                    explorerTxUrl
            );
        }
    }

    private VerificaPubblicaResponse buildResponse(boolean autentico,
                                                   String statoVerifica,
                                                   String messaggio,
                                                   Lotto lotto,
                                                   Caseificio caseificio,
                                                   String hashDbRicalcolato,
                                                   String hashOnChain,
                                                   Instant timestampOnChain,
                                                   String produttoreOnChain,
                                                   String networkMode,
                                                   String explorerTxUrl) {
        return new VerificaPubblicaResponse(
                autentico,
                statoVerifica,
                messaggio,
                lotto.getCodiceLotto(),
                lotto.getTipoFormaggio(),
                lotto.getDataProduzione(),
                lotto.getQuantitaKg(),
                lotto.getNote(),
                caseificio.getRagioneSociale(),
                caseificio.getLocalita(),
                caseificio.getPianoSaas(),
                caseificio.getWalletAddress(),
                hashDbRicalcolato,
                hashOnChain,
                lotto.getTxHash(),
                timestampOnChain,
                produttoreOnChain,
                networkMode,
                explorerTxUrl
        );
    }

    private Instant toInstantOrNull(BigInteger epochSeconds) {
        if (epochSeconds == null || epochSeconds.signum() <= 0) {
            return null;
        }
        return Instant.ofEpochSecond(epochSeconds.longValue());
    }

    private String buildExplorerTxUrl(String txHash) {
        String baseUrl = blockchainProperties.getExplorerTxBaseUrl();
        if (txHash == null || txHash.isBlank() || baseUrl == null || baseUrl.isBlank()) {
            return null;
        }
        String normalizedBase = baseUrl.trim();
        if (!normalizedBase.endsWith("/")) {
            normalizedBase = normalizedBase + "/";
        }
        return normalizedBase + txHash.trim();
    }
}
