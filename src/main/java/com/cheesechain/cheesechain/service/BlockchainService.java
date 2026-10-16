package com.cheesechain.cheesechain.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.methods.response.Web3ClientVersion;

import java.io.IOException;

@Service
public class BlockchainService {

    @Autowired
    private Web3j web3j;

    @Value("${cheesechain.blockchain.contract-address:0x0000000000000000000000000000000000000000}")
    private String contractAddress;

    @Value("${cheesechain.blockchain.private-key:0x0000000000000000000000000000000000000000000000000000000000000000}")
    private String privateKey;

    /**
     * Verifica lo stato della connessione al nodo Blockchain.
     */
    public String getClientVersion() {
        try {
            // METODO CORRETTO: web3ClientVersion()
            Web3ClientVersion web3ClientVersion = web3j.web3ClientVersion().send();
            return web3ClientVersion.getWeb3ClientVersion();
        } catch (IOException e) {
            return "Errore di connessione alla Blockchain: " + e.getMessage();
        }
    }

    /**
     * Simula/Invia la registrazione dell'hash del lotto sulla Blockchain.
     */
    public String registraLottoOnChain(String codiceLotto, String hashHex) {
        // Se non e impostata una chiave privata reale, simuliamo la transazione (Modalita Mock/Dev)
        if (privateKey.startsWith("0x0000000000000000000000000000000000000000")) {
            String fakeTxHash = "0x" + Long.toHexString(System.currentTimeMillis()) + "e3f8194b9281a039d";
            System.out.println(">>> [BLOCKCHAIN MOCK] Transazione inviata per lotto " + codiceLotto);
            System.out.println(">>> [BLOCKCHAIN MOCK] Hash Transazione generato: " + fakeTxHash);
            return fakeTxHash;
        }

        try {
            Credentials credentials = Credentials.create(privateKey);
            return "0x_TX_HASH_REALE";
        } catch (Exception e) {
            throw new RuntimeException("Errore durante l'invio della transazione Blockchain", e);
        }
    }
}