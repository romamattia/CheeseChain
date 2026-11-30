package com.cheesechain.cheesechain.service;

import com.cheesechain.cheesechain.config.BlockchainProperties;
import com.cheesechain.cheesechain.contract.CheeseChainRegistryContract;
import com.cheesechain.cheesechain.contract.CheeseChainRegistryContract.NotarizzazioneOnChainResult;
import com.cheesechain.cheesechain.contract.CheeseChainRegistryContract.OnChainLottoRecord;
import com.cheesechain.cheesechain.exception.BlockchainUnavailableException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.web3j.abi.datatypes.Address;
import org.web3j.crypto.Credentials;
import org.web3j.crypto.Keys;
import org.web3j.protocol.Web3j;

import java.math.BigInteger;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Servizio di astrazione per la notarizzazione su blockchain EVM (modalità mock e real).
 * Firma le transazioni con il wallet custodial segregato di ciascun caseificio (NFR-S2).
 */
@Service
@RequiredArgsConstructor
public class BlockchainService {

    private static final BigInteger MOCK_GAS_USED = BigInteger.valueOf(65_000L);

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

        NotarizzazioneOnChainResult result = registryContract.registraLotto(
                web3j,
                caseificioCredentials,
                properties.getChainId(),
                contractAddress.trim(),
                codiceLotto,
                dataHashSha256
        );

        return new NotarizzazioneOnChainResult(
                result.txHash(),
                result.gasUsed(),
                properties.getEstimatedGasCostEur()
        );
    }

    /**
     * Legge i metadati notarizzati di un lotto dal registro (in memoria in mock, via eth_call in real).
     */
    public OnChainLottoRecord getLottoHash(String codiceLotto) {
        if (!properties.isRealMode()) {
            return mockRegistry.getOrDefault(
                    codiceLotto,
                    new OnChainLottoRecord("0".repeat(64), BigInteger.ZERO, Address.DEFAULT.getValue(), false)
            );
        }

        String contractAddress = properties.getContractAddress();
        if (contractAddress == null || contractAddress.isBlank()) {
            throw new BlockchainUnavailableException("Indirizzo dello smart contract CheeseChainRegistry non configurato");
        }
        return registryContract.getLottoHash(web3j, contractAddress.trim(), codiceLotto);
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

        OnChainLottoRecord existing = mockRegistry.putIfAbsent(codiceLotto, newRecord);
        if (existing != null) {
            throw new IllegalStateException("Lotto già presente nel registro blockchain mock: " + codiceLotto);
        }

        return new NotarizzazioneOnChainResult(
                generaMockTxHash(),
                MOCK_GAS_USED,
                properties.getEstimatedGasCostEur()
        );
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
}
