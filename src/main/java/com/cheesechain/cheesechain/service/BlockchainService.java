package com.cheesechain.cheesechain.service;

import com.cheesechain.cheesechain.contract.LottoRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.tx.gas.DefaultGasProvider;
import org.web3j.utils.Numeric;

@Service
public class BlockchainService {

    @Autowired
    private Web3j web3j;

    @Value("${cheesechain.blockchain.contract-address:0x0000000000000000000000000000000000000000}")
    private String contractAddress;

    @Value("${cheesechain.blockchain.private-key:0x0000000000000000000000000000000000000000000000000000000000000000}")
    private String privateKey;

    /**
     * Invia l'hash del lotto alla Blockchain o genera una simulazione se in ambiente di test.
     */
    public String registraLottoOnChain(String codiceLotto, String hashHex) {
        // Fallback in Modalita Mock/Dev se le credenziali non sono ancora collegate a Ganache/Testnet
        if (privateKey.startsWith("0x00000000000000000000000000000000") ||
                contractAddress.startsWith("0x0000000000000000")) {

            String fakeTxHash = "0x" + Long.toHexString(System.currentTimeMillis()) + "e3f8194b9281a039d";
            System.out.println(">>> [BLOCKCHAIN MOCK] Registrazione simulata per lotto: " + codiceLotto);
            System.out.println(">>> [BLOCKCHAIN MOCK] Tx Hash generato: " + fakeTxHash);
            return fakeTxHash;
        }

        try {
            Credentials credentials = Credentials.create(privateKey);
            LottoRegistry contract = LottoRegistry.load(
                    contractAddress,
                    web3j,
                    credentials,
                    new DefaultGasProvider()
            );

            byte[] hashBytes = Numeric.hexStringToByteArray(hashHex);
            System.out.println(">>> [BLOCKCHAIN REAL] Invio transazione su Smart Contract per: " + codiceLotto);

            TransactionReceipt receipt = contract.registraLotto(codiceLotto, hashBytes).send();

            String txHash = receipt.getTransactionHash();
            System.out.println(">>> [BLOCKCHAIN REAL] Transazione confermata! Tx Hash: " + txHash);
            return txHash;

        } catch (Exception e) {
            System.err.println(">>> [BLOCKCHAIN ERROR] Errore durante l'invio della transazione: " + e.getMessage());
            throw new RuntimeException("Errore durante la registrazione su Blockchain", e);
        }
    }
}