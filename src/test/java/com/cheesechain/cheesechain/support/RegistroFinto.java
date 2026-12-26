package com.cheesechain.cheesechain.support;

import com.cheesechain.cheesechain.contract.CheeseChainRegistryContract;
import com.cheesechain.cheesechain.exception.BlockchainUnavailableException;
import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;

import java.math.BigInteger;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Contratto simulato in memoria per provare la modalità real senza un nodo EVM:
 * permette di simulare nodo spento, timeout dopo l'invio e record scritti da un altro firmatario.
 */
public class RegistroFinto extends CheeseChainRegistryContract {

    public static final String TX_HASH = "0x" + "a".repeat(64);
    /** 88.000 gas a 2 gwei. */
    public static final RicevutaRegistrazione RICEVUTA =
            new RicevutaRegistrazione(TX_HASH, BigInteger.valueOf(88_000L), BigInteger.valueOf(2_000_000_000L));

    private final Map<String, OnChainLottoRecord> registro = new ConcurrentHashMap<>();

    /** Nodo RPC spento. */
    public volatile boolean offline;
    /** La transazione parte e viene minata, ma la ricevuta non arriva in tempo. */
    public volatile boolean timeoutDopoInvio;
    /** La transazione parte, la ricevuta non arriva e la transazione resta in coda. */
    public volatile boolean transazioneInCoda;
    public final AtomicInteger invii = new AtomicInteger();

    public void reset() {
        registro.clear();
        offline = false;
        timeoutDopoInvio = false;
        transazioneInCoda = false;
        invii.set(0);
    }

    /** Scrive un record arbitrario, come se fosse già presente sulla blockchain. */
    public void scriviRecord(String produttoreInterrogato, String codiceLotto, String hash, String firmatario) {
        registro.put(chiave(produttoreInterrogato, codiceLotto),
                new OnChainLottoRecord(hash, BigInteger.valueOf(1_700_000_000L), firmatario, true));
    }

    @Override
    public RicevutaRegistrazione registraLotto(Web3j web3j,
                                                     Credentials credentials,
                                                     long chainId,
                                                     String contractAddress,
                                                     String codiceLotto,
                                                     String dataHashSha256) {
        verificaOnline();
        invii.incrementAndGet();
        if (transazioneInCoda) {
            throw new BlockchainUnavailableException("Timeout (simulazione test)", null, TX_HASH);
        }
        scriviRecord(credentials.getAddress(), codiceLotto, dataHashSha256, credentials.getAddress());
        if (timeoutDopoInvio) {
            throw new BlockchainUnavailableException("Timeout (simulazione test)", null, TX_HASH);
        }
        return RICEVUTA;
    }

    @Override
    public Optional<RicevutaRegistrazione> leggiRicevuta(Web3j web3j, String txHash) {
        verificaOnline();
        return transazioneInCoda ? Optional.empty() : Optional.of(RICEVUTA);
    }

    @Override
    public boolean isTransazioneInCoda(Web3j web3j, String txHash) {
        verificaOnline();
        return transazioneInCoda;
    }

    @Override
    public OnChainLottoRecord getLottoHash(Web3j web3j, String contractAddress, String produttore, String codiceLotto) {
        verificaOnline();
        return registro.getOrDefault(chiave(produttore, codiceLotto),
                new OnChainLottoRecord("0".repeat(64), BigInteger.ZERO, "0x" + "0".repeat(40), false));
    }

    private void verificaOnline() {
        if (offline) {
            throw new BlockchainUnavailableException("Nodo RPC non raggiungibile (simulazione test)");
        }
    }

    private String chiave(String produttore, String codiceLotto) {
        return produttore.toLowerCase() + "|" + codiceLotto;
    }
}
