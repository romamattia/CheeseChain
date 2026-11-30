package com.cheesechain.cheesechain.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/**
 * Proprietà di configurazione per l'integrazione Web3j / Blockchain (FR-S2, NFR-S5).
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "cheesechain.blockchain")
public class BlockchainProperties {

    /** Modalità operativa: "mock" oppure "real". */
    private String mode = "mock";

    /** URL dell'endpoint RPC EVM (es. Ganache locale o Sepolia/Amoy). */
    private String rpcUrl = "http://127.0.0.1:7545";

    /** Indirizzo dello smart contract CheeseChainRegistry deployato. */
    private String contractAddress = "";

    /** Chain ID EVM (1337 Ganache, 11155111 Sepolia, 80002 Polygon Amoy). */
    private long chainId = 1337L;

    /** Chiave privata opzionale del wallet sponsor per top-up automatico gas (solo locale/testnet). */
    private String sponsorPrivateKey = "";

    /** Costo medio stimato del gas per singola notarizzazione in EUR (PoS/L2). */
    private BigDecimal estimatedGasCostEur = new BigDecimal("0.003");

    /** URL base opzionale dell'explorer EVM per costruire il link pubblico alla transazione (es. Sepolia/Amoy). */
    private String explorerTxBaseUrl = "";

    public boolean isRealMode() {
        return "real".equalsIgnoreCase(mode != null ? mode.trim() : "");
    }
}
