package com.cheesechain.cheesechain.config;

import jakarta.annotation.PostConstruct;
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

    /** Modalità operativa: mock oppure real. Se manca o è errata l'avvio si blocca: nessun ripiego silenzioso sul mock. */
    private ModalitaBlockchain mode;

    /** URL dell'endpoint RPC EVM (es. Ganache locale o Sepolia/Amoy). */
    private String rpcUrl = "http://127.0.0.1:7545";

    /** Indirizzo dello smart contract CheeseChainRegistry deployato. */
    private String contractAddress = "";

    /** Chain ID EVM (1337 Ganache, 11155111 Sepolia, 80002 Polygon Amoy). */
    private long chainId = 1337L;

    /** Chiave privata opzionale del wallet sponsor per top-up automatico gas (solo locale/testnet). */
    private String sponsorPrivateKey = "";

    /** Prezzo in EUR di una unità della moneta nativa della rete (ETH, oppure POL su Polygon): converte il gas in euro. */
    private BigDecimal ethEurRate = new BigDecimal("3000");

    /** Costo stimato in EUR di una notarizzazione, usato solo in modalità mock. */
    private BigDecimal estimatedGasCostEur = new BigDecimal("0.003");

    /** URL base opzionale dell'explorer EVM per costruire il link pubblico alla transazione (es. Sepolia/Amoy). */
    private String explorerTxBaseUrl = "";

    public boolean isRealMode() {
        return mode == ModalitaBlockchain.REAL;
    }

    /** Nome della modalità esposto alle pagine web: "real" oppure "mock". */
    public String getNetworkMode() {
        return isRealMode() ? "real" : "mock";
    }

    @PostConstruct
    void validaConfigurazione() {
        if (mode == null) {
            throw new IllegalStateException("cheesechain.blockchain.mode deve valere mock oppure real");
        }
        if (ethEurRate == null || ethEurRate.signum() <= 0) {
            throw new IllegalStateException("cheesechain.blockchain.eth-eur-rate deve essere maggiore di zero");
        }
    }
}
