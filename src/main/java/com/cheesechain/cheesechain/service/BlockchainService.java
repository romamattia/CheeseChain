package com.cheesechain.cheesechain.service;

import com.cheesechain.cheesechain.config.BlockchainProperties;
import com.cheesechain.cheesechain.contract.CheeseChainRegistryContract;
import com.cheesechain.cheesechain.contract.CheeseChainRegistryContract.OnChainLottoRecord;
import com.cheesechain.cheesechain.contract.CheeseChainRegistryContract.RicevutaRegistrazione;
import com.cheesechain.cheesechain.exception.BlockchainUnavailableException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.web3j.abi.datatypes.Address;
import org.web3j.crypto.Credentials;
import org.web3j.crypto.Keys;
import org.web3j.protocol.Web3j;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Servizio di astrazione per la notarizzazione su blockchain EVM (modalità mock e real).
 * Firma le transazioni con il wallet custodial segregato di ciascun caseificio (NFR-S2).
 */
@Service
@RequiredArgsConstructor
public class BlockchainService {

    /** Stima realistica del gas di registraLotto, usata solo in modalità mock. */
    private static final BigInteger MOCK_GAS_USED = BigInteger.valueOf(90_000L);
    private static final int DECIMALI_WEI = 18;
    private static final int DECIMALI_EUR = 6;

    private final BlockchainProperties properties;
    private final Web3j web3j;
    private final CheeseChainRegistryContract registryContract;
    private final KmsService kmsService;

    private final Map<String, OnChainLottoRecord> mockRegistry = new ConcurrentHashMap<>();
    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Registra on-chain l'impronta SHA-256 di un lotto firmando con la chiave privata cifrata del caseificio.
     */
    public NotarizzazioneOnChainResult registraLottoOnChain(String codiceLotto,
                                                            String dataHashSha256,
                                                            String encryptedPrivateKey) {
        String privateKeyHex = kmsService.decryptPrivateKey(encryptedPrivateKey);
        Credentials caseificioCredentials = Credentials.create(privateKeyHex);

        if (!properties.isRealMode()) {
            return registraInMockMode(codiceLotto, dataHashSha256, caseificioCredentials);
        }

        String contractAddress = properties.getContractAddress();
        if (contractAddress == null || contractAddress.isBlank()) {
            throw new BlockchainUnavailableException("Indirizzo dello smart contract CheeseChainRegistry non configurato");
        }

        String sponsorKey = properties.getSponsorPrivateKey();
        if (sponsorKey != null && !sponsorKey.isBlank()) {
            Credentials sponsorCredentials = Credentials.create(sponsorKey.trim());
            registryContract.topUpGasIfNeeded(
                    web3j,
                    properties.getChainId(),
                    sponsorCredentials,
                    caseificioCredentials.getAddress()
            );
        }

        RicevutaRegistrazione ricevuta = registryContract.registraLotto(
                web3j,
                caseificioCredentials,
                properties.getChainId(),
                contractAddress.trim(),
                codiceLotto,
                dataHashSha256
        );

        return toResult(ricevuta);
    }

    /**
     * Recupera gas e costo di una transazione inviata in precedenza e confermata solo dopo il timeout.
     * Se la ricevuta non è disponibile restituisce il solo txHash.
     */
    public NotarizzazioneOnChainResult recuperaNotarizzazione(String txHash) {
        if (!properties.isRealMode() || txHash == null) {
            return new NotarizzazioneOnChainResult(txHash, null, null);
        }
        return registryContract.leggiRicevuta(web3j, txHash)
                .map(this::toResult)
                .orElse(new NotarizzazioneOnChainResult(txHash, null, null));
    }

    /**
     * Indica se la transazione è ancora in attesa di essere minata: in quel caso non va inviata di nuovo.
     */
    public boolean isTransazioneInCoda(String txHash) {
        return properties.isRealMode() && txHash != null && registryContract.isTransazioneInCoda(web3j, txHash);
    }

    private NotarizzazioneOnChainResult toResult(RicevutaRegistrazione ricevuta) {
        return new NotarizzazioneOnChainResult(
                ricevuta.txHash(),
                ricevuta.gasUsed(),
                calcolaCostoEur(ricevuta)
        );
    }

    /**
     * Costo reale in euro: gas consumato x prezzo pagato per unità di gas (wei) x cambio configurato.
     * Null se il nodo non comunica il prezzo effettivo.
     */
    private BigDecimal calcolaCostoEur(RicevutaRegistrazione ricevuta) {
        if (ricevuta.gasUsed() == null || ricevuta.prezzoGasWei() == null) {
            return null;
        }
        BigInteger costoWei = ricevuta.gasUsed().multiply(ricevuta.prezzoGasWei());
        return new BigDecimal(costoWei, DECIMALI_WEI)
                .multiply(properties.getEthEurRate())
                .setScale(DECIMALI_EUR, RoundingMode.HALF_UP);
    }

    /**
     * Legge dal registro del produttore i metadati notarizzati di un lotto (in memoria in mock, via eth_call in real).
     */
    public OnChainLottoRecord getLottoHash(String walletProduttore, String codiceLotto) {
        if (!properties.isRealMode()) {
            return mockRegistry.getOrDefault(
                    chiaveMock(walletProduttore, codiceLotto),
                    new OnChainLottoRecord("0".repeat(64), BigInteger.ZERO, Address.DEFAULT.getValue(), false)
            );
        }

        String contractAddress = properties.getContractAddress();
        if (contractAddress == null || contractAddress.isBlank()) {
            throw new BlockchainUnavailableException("Indirizzo dello smart contract CheeseChainRegistry non configurato");
        }
        return registryContract.getLottoHash(web3j, contractAddress.trim(), walletProduttore, codiceLotto);
    }

    private NotarizzazioneOnChainResult registraInMockMode(String codiceLotto,
                                                           String dataHashSha256,
                                                           Credentials credentials) {
        String produttore = Keys.toChecksumAddress(credentials.getAddress());
        OnChainLottoRecord newRecord = new OnChainLottoRecord(
                dataHashSha256,
                BigInteger.valueOf(Instant.now().getEpochSecond()),
                produttore,
                true
        );

        OnChainLottoRecord existing = mockRegistry.putIfAbsent(chiaveMock(produttore, codiceLotto), newRecord);
        if (existing != null) {
            // Stesso esito del contratto reale, che annulla la transazione (require non soddisfatta)
            throw new BlockchainUnavailableException("Lotto già presente nel registro blockchain mock: " + codiceLotto);
        }

        return new NotarizzazioneOnChainResult(
                generaMockTxHash(),
                MOCK_GAS_USED,
                properties.getEstimatedGasCostEur()
        );
    }

    /** Come nel contratto Solidity, il registro simulato è separato per produttore. */
    private String chiaveMock(String walletProduttore, String codiceLotto) {
        return walletProduttore.toLowerCase(Locale.ROOT) + "|" + codiceLotto;
    }

    private String generaMockTxHash() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return "0x" + HexFormat.of().formatHex(bytes);
    }

    /**
     * Svuota il registro simulato in memoria (utilizzato per isolamento nei test).
     */
    public void clearMockRegistry() {
        mockRegistry.clear();
    }

    /**
     * Esito della notarizzazione on-chain, con gas consumato e costo in euro (null se non noti).
     */
    public record NotarizzazioneOnChainResult(
            String txHash,
            BigInteger gasUsed,
            BigDecimal gasCostEur
    ) {
    }
}
