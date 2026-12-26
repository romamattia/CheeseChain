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
     * La blockchain viene interrogata sempre, qualunque sia lo stato salvato sul database:
     * lo stato è un dato off-chain e chi manomette il database potrebbe alterarlo.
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
        String walletProduttore = lotto.getCaseificio().getWalletAddress();

        OnChainLottoRecord onChain;
        try {
            onChain = blockchainService.getLottoHash(walletProduttore, codiceNormalizzato);
        } catch (BlockchainUnavailableException ex) {
            return buildResponse(
                    STATO_RPC_UNAVAILABLE,
                    "Nodo blockchain temporaneamente non raggiungibile in lettura: impossibile completare la verifica crittografica on-chain in questo momento.",
                    lotto,
                    null
            );
        }

        if (!onChain.exists()) {
            return lotto.getStato() == StatoNotarizzazione.NOTARIZED
                    ? buildResponse(STATO_TAMPERED, messaggioRecordAssente(), lotto, null)
                    : buildResponse(
                            STATO_PENDING,
                            "La notarizzazione on-chain di questo lotto è in attesa di conferma sulla blockchain.",
                            lotto,
                            null
                    );
        }

        if (!onChain.produttore().equalsIgnoreCase(walletProduttore)) {
            return buildResponse(
                    STATO_TAMPERED,
                    "ATTENZIONE: il lotto è stato registrato su blockchain da un indirizzo diverso dal wallet del produttore dichiarato.",
                    lotto,
                    onChain
            );
        }

        if (!hashService.calcolaHashLotto(lotto).equalsIgnoreCase(onChain.hashDati())) {
            return buildResponse(
                    STATO_TAMPERED,
                    "ATTENZIONE: Manomissione o discrepanza rilevata! L'impronta SHA-256 ricalcolata dal database non corrisponde all'hash immutabile registrato su blockchain.",
                    lotto,
                    onChain
            );
        }

        return buildResponse(
                STATO_AUTHENTIC,
                "Prodotto autentico e certificato: l'impronta SHA-256 calcolata dai dati corrisponde esattamente a quella immutabile su blockchain.",
                lotto,
                onChain
        );
    }

    private String messaggioRecordAssente() {
        String messaggio = "ATTENZIONE: Il lotto risulta notarizzato sul database ma non è presente alcun record sullo smart contract blockchain.";
        return blockchainProperties.isRealMode()
                ? messaggio
                : messaggio + " Modalità demo: il registro simulato si azzera a ogni riavvio del server.";
    }

    /**
     * Compone la risposta pubblica. onChain è null quando il record non esiste o il nodo non risponde.
     * Ragione sociale e località sono quelle copiate nel lotto e coperte dall'hash, non quelle attuali del profilo.
     */
    private VerificaPubblicaResponse buildResponse(String statoVerifica,
                                                   String messaggio,
                                                   Lotto lotto,
                                                   OnChainLottoRecord onChain) {
        Caseificio caseificio = lotto.getCaseificio();
        return new VerificaPubblicaResponse(
                STATO_AUTHENTIC.equals(statoVerifica),
                statoVerifica,
                messaggio,
                lotto.getCodiceLotto(),
                lotto.getTipoFormaggio(),
                lotto.getDataProduzione(),
                lotto.getQuantitaKg(),
                lotto.getNote(),
                lotto.getProduttoreRagioneSociale(),
                lotto.getProduttoreLocalita(),
                caseificio.getPianoSaas(),
                caseificio.getWalletAddress(),
                hashService.costruisciStringaCanonica(lotto),
                hashService.calcolaHashLotto(lotto),
                onChain == null ? null : onChain.hashDati(),
                lotto.getTxHash(),
                onChain == null ? null : toInstantOrNull(onChain.timestamp()),
                onChain == null ? null : onChain.produttore(),
                blockchainProperties.getNetworkMode(),
                buildExplorerTxUrl(lotto.getTxHash())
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
