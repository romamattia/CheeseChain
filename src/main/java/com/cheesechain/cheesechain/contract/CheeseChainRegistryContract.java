package com.cheesechain.cheesechain.contract;

import com.cheesechain.cheesechain.exception.BlockchainUnavailableException;
import org.springframework.stereotype.Component;
import org.web3j.abi.FunctionEncoder;
import org.web3j.abi.FunctionReturnDecoder;
import org.web3j.abi.TypeReference;
import org.web3j.abi.datatypes.Address;
import org.web3j.abi.datatypes.Bool;
import org.web3j.abi.datatypes.Function;
import org.web3j.abi.datatypes.Type;
import org.web3j.abi.datatypes.Utf8String;
import org.web3j.abi.datatypes.generated.Bytes32;
import org.web3j.abi.datatypes.generated.Uint256;
import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameterName;
import org.web3j.protocol.core.methods.request.Transaction;
import org.web3j.protocol.core.methods.response.EthCall;
import org.web3j.protocol.core.methods.response.EthGasPrice;
import org.web3j.protocol.core.methods.response.EthGetBalance;
import org.web3j.protocol.core.methods.response.EthSendTransaction;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.protocol.exceptions.TransactionException;
import org.web3j.tx.RawTransactionManager;
import org.web3j.tx.gas.DefaultGasProvider;
import org.web3j.tx.response.PollingTransactionReceiptProcessor;
import org.web3j.utils.Numeric;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Collections;
import java.util.List;

/**
 * Client Java basato sulle API standard Web3j per interagire con lo smart contract CheeseChainRegistry.sol
 * senza dipendere da solc locale o plugin Maven di generazione wrapper.
 */
@Component
public class CheeseChainRegistryContract {

    public static final BigInteger DEFAULT_CONTRACT_GAS_LIMIT = BigInteger.valueOf(250_000L);
    private static final BigInteger TRANSFER_GAS_LIMIT = BigInteger.valueOf(21_000L);
    private static final long POLLING_INTERVAL_MS = 1000L;
    private static final int POLLING_ATTEMPTS = 30;

    /**
     * Invoca la funzione write registraLotto(string,bytes32) firmando con le credenziali del caseificio.
     */
    public NotarizzazioneOnChainResult registraLotto(Web3j web3j,
                                                     Credentials credentials,
                                                     long chainId,
                                                     String contractAddress,
                                                     String codiceLotto,
                                                     String dataHashSha256) {
        byte[] hashBytes = Numeric.hexStringToByteArray(dataHashSha256);
        if (hashBytes.length != 32) {
            throw new IllegalArgumentException("L'impronta SHA-256 deve essere esattamente di 32 byte");
        }

        Function function = new Function(
                "registraLotto",
                List.of(new Utf8String(codiceLotto), new Bytes32(hashBytes)),
                Collections.emptyList()
        );
        String encodedFunction = FunctionEncoder.encode(function);

        try {
            BigInteger gasPrice = resolveGasPrice(web3j);
            RawTransactionManager txManager = new RawTransactionManager(web3j, credentials, chainId);
            EthSendTransaction sendTx = txManager.sendTransaction(
                    gasPrice,
                    DEFAULT_CONTRACT_GAS_LIMIT,
                    contractAddress,
                    encodedFunction,
                    BigInteger.ZERO
            );

            if (sendTx.hasError()) {
                throw new BlockchainUnavailableException(
                        "Errore RPC durante l'invio della transazione: " + sendTx.getError().getMessage()
                );
            }

            PollingTransactionReceiptProcessor receiptProcessor =
                    new PollingTransactionReceiptProcessor(web3j, POLLING_INTERVAL_MS, POLLING_ATTEMPTS);
            TransactionReceipt receipt = receiptProcessor.waitForTransactionReceipt(sendTx.getTransactionHash());

            if (!receipt.isStatusOK()) {
                throw new BlockchainUnavailableException(
                        "Transazione smart contract fallita on-chain (status=" + receipt.getStatus() + ")"
                );
            }

            return new NotarizzazioneOnChainResult(receipt.getTransactionHash(), receipt.getGasUsed(), null);
        } catch (BlockchainUnavailableException e) {
            throw e;
        } catch (IOException | TransactionException | RuntimeException e) {
            throw new BlockchainUnavailableException("Nodo blockchain RPC non raggiungibile o timeout transazione", e);
        }
    }

    /**
     * Verifica il saldo ETH/MATIC del wallet custodial del caseificio e, se insufficiente,
     * esegue un piccolo top-up dal wallet sponsor per coprire il gas (NFR-U1).
     */
    public void topUpGasIfNeeded(Web3j web3j,
                                 long chainId,
                                 Credentials sponsorCredentials,
                                 String targetWalletAddress) {
        try {
            BigInteger gasPrice = resolveGasPrice(web3j);
            BigInteger minimumBudgetWei = gasPrice.multiply(DEFAULT_CONTRACT_GAS_LIMIT);

            EthGetBalance balanceResponse = web3j
                    .ethGetBalance(targetWalletAddress, DefaultBlockParameterName.LATEST)
                    .send();
            if (balanceResponse.hasError()) {
                throw new BlockchainUnavailableException(
                        "Impossibile leggere il saldo gas del wallet custodial: " + balanceResponse.getError().getMessage()
                );
            }

            if (balanceResponse.getBalance().compareTo(minimumBudgetWei) >= 0) {
                return;
            }

            BigInteger topUpWei = minimumBudgetWei.multiply(BigInteger.valueOf(3));
            RawTransactionManager sponsorTxManager = new RawTransactionManager(web3j, sponsorCredentials, chainId);
            EthSendTransaction topUpTx = sponsorTxManager.sendTransaction(
                    gasPrice,
                    TRANSFER_GAS_LIMIT,
                    targetWalletAddress,
                    "",
                    topUpWei
            );

            if (topUpTx.hasError()) {
                throw new BlockchainUnavailableException(
                        "Errore durante il top-up gas dal wallet sponsor: " + topUpTx.getError().getMessage()
                );
            }

            PollingTransactionReceiptProcessor receiptProcessor =
                    new PollingTransactionReceiptProcessor(web3j, POLLING_INTERVAL_MS, POLLING_ATTEMPTS);
            TransactionReceipt receipt = receiptProcessor.waitForTransactionReceipt(topUpTx.getTransactionHash());
            if (!receipt.isStatusOK()) {
                throw new BlockchainUnavailableException("Top-up gas dal wallet sponsor non confermato on-chain");
            }
        } catch (BlockchainUnavailableException e) {
            throw e;
        } catch (IOException | TransactionException | RuntimeException e) {
            throw new BlockchainUnavailableException("Errore di rete durante il finanziamento gas del wallet custodial", e);
        }
    }

    /**
     * Invoca la funzione view getLottoHash(string) sullo smart contract CheeseChainRegistry.
     */
    @SuppressWarnings("rawtypes")
    public OnChainLottoRecord getLottoHash(Web3j web3j, String contractAddress, String codiceLotto) {
        Function function = new Function(
                "getLottoHash",
                List.of(new Utf8String(codiceLotto)),
                List.of(
                        new TypeReference<Bytes32>() {},
                        new TypeReference<Uint256>() {},
                        new TypeReference<Address>() {},
                        new TypeReference<Bool>() {}
                )
        );
        String encodedFunction = FunctionEncoder.encode(function);

        try {
            EthCall ethCall = web3j.ethCall(
                    Transaction.createEthCallTransaction(Address.DEFAULT.getValue(), contractAddress, encodedFunction),
                    DefaultBlockParameterName.LATEST
            ).send();

            if (ethCall.hasError()) {
                throw new BlockchainUnavailableException(
                        "Errore RPC durante la lettura getLottoHash: " + ethCall.getError().getMessage()
                );
            }

            List<Type> decoded = FunctionReturnDecoder.decode(ethCall.getValue(), function.getOutputParameters());
            if (decoded.size() < 4) {
                throw new BlockchainUnavailableException("Risposta ABI inattesa dal contratto CheeseChainRegistry");
            }

            byte[] hashBytes = (byte[]) decoded.get(0).getValue();
            String hashHex = Numeric.toHexStringNoPrefix(hashBytes);
            BigInteger timestamp = (BigInteger) decoded.get(1).getValue();
            String produttore = (String) decoded.get(2).getValue();
            Boolean exists = (Boolean) decoded.get(3).getValue();

            return new OnChainLottoRecord(hashHex, timestamp, produttore, Boolean.TRUE.equals(exists));
        } catch (BlockchainUnavailableException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new BlockchainUnavailableException("Nodo blockchain RPC non raggiungibile in lettura", e);
        }
    }

    private BigInteger resolveGasPrice(Web3j web3j) throws IOException {
        EthGasPrice ethGasPrice = web3j.ethGasPrice().send();
        if (ethGasPrice.hasError() || ethGasPrice.getGasPrice() == null
                || ethGasPrice.getGasPrice().compareTo(BigInteger.ZERO) <= 0) {
            return DefaultGasProvider.GAS_PRICE;
        }
        return ethGasPrice.getGasPrice();
    }

    /**
     * Esito della transazione di notarizzazione on-chain.
     */
    public record NotarizzazioneOnChainResult(
            String txHash,
            BigInteger gasUsed,
            BigDecimal gasCostEur
    ) {
    }

    /**
     * Record restituito dalla lettura getLottoHash(string) sullo smart contract.
     */
    public record OnChainLottoRecord(
            String hashDati,
            BigInteger timestamp,
            String produttore,
            boolean exists
    ) {
    }
}
