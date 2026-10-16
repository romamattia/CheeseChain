package com.cheesechain.cheesechain.contract;

import io.reactivex.Flowable;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import org.web3j.abi.EventEncoder;
import org.web3j.abi.TypeReference;
import org.web3j.abi.datatypes.Address;
import org.web3j.abi.datatypes.Bool;
import org.web3j.abi.datatypes.Event;
import org.web3j.abi.datatypes.Function;
import org.web3j.abi.datatypes.Type;
import org.web3j.abi.datatypes.Utf8String;
import org.web3j.abi.datatypes.generated.Bytes32;
import org.web3j.abi.datatypes.generated.Uint256;
import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameter;
import org.web3j.protocol.core.RemoteCall;
import org.web3j.protocol.core.RemoteFunctionCall;
import org.web3j.protocol.core.methods.request.EthFilter;
import org.web3j.protocol.core.methods.response.BaseEventResponse;
import org.web3j.protocol.core.methods.response.Log;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.tuples.generated.Tuple4;
import org.web3j.tx.Contract;
import org.web3j.tx.TransactionManager;
import org.web3j.tx.gas.ContractGasProvider;

/**
 * <p>Auto generated code.
 * <p><strong>Do not modify!</strong>
 * <p>Please use the <a href="https://docs.web3j.io/command_line.html">web3j command line tools</a>,
 * or the org.web3j.codegen.SolidityFunctionWrapperGenerator in the 
 * <a href="https://github.com/web3j/web3j/tree/master/codegen">codegen module</a> to update.
 *
 * <p>Generated with web3j version 4.10.0.
 */
@SuppressWarnings("rawtypes")
public class LottoRegistry extends Contract {
    public static final String BINARY = "6080604052348015600e575f5ffd5b506104908061001c5f395ff3fe608060405234801561000f575f5ffd5b5060043610610034575f3560e01c80639c8aa23e14610038578063d38df67114610085575b5f5ffd5b61004b610046366004610385565b61009a565b60405161007c949392919093845260208401929092526001600160a01b031660408301521515606082015260800190565b60405180910390f35b6100986100933660046103bf565b61010e565b005b5f5f5f5f5f5f866040516100ae9190610401565b9081526040805160209281900383018120608082018352805480835260018201549483018590526002909101546001600160a01b038116938301849052600160a01b900460ff161515606090920182905299929850909650945092505050565b5f8260405161011d9190610401565b9081526040519081900360200190206002015460ff600160a01b90910416156101a45760405162461bcd60e51b815260206004820152602e60248201527f4572726f72653a204c6f74746f20676961207265676973747261746f2073756c60448201526d6c6120626c6f636b636861696e2160901b60648201526084015b60405180910390fd5b5f82511161020a5760405162461bcd60e51b815260206004820152602d60248201527f4572726f72653a20496c20636f64696365206c6f74746f206e6f6e2070756f2060448201526c6573736572652076756f746f2160981b606482015260840161019b565b6040805160808101825282815242602082015233818301526001606082015290515f90610238908590610401565b9081526040805191829003602090810183208451815590840151600182015590830151600290910180546060909401511515600160a01b026001600160a81b03199094166001600160a01b039092169190911792909217909155339061029f908490610401565b60405180910390207ff96d42127b2be8812d8dd7155f82e7f8cb766862a15d728432c9cbfb5c31103b8484426040516102da93929190610417565b60405180910390a35050565b634e487b7160e01b5f52604160045260245ffd5b5f82601f830112610309575f5ffd5b813567ffffffffffffffff811115610323576103236102e6565b604051601f8201601f19908116603f0116810167ffffffffffffffff81118282101715610352576103526102e6565b604052818152838201602001851015610369575f5ffd5b816020850160208301375f918101602001919091529392505050565b5f60208284031215610395575f5ffd5b813567ffffffffffffffff8111156103ab575f5ffd5b6103b7848285016102fa565b949350505050565b5f5f604083850312156103d0575f5ffd5b823567ffffffffffffffff8111156103e6575f5ffd5b6103f2858286016102fa565b95602094909401359450505050565b5f82518060208501845e5f920191825250919050565b606081525f84518060608401528060208701608085015e5f608082850101526080601f19601f83011684010191505083602083015282604083015294935050505056fea2646970667358221220557534545ea9011071a507b2e930f896c504ed8a0f1c171ae5d86244baa2ef4564736f6c63430008230033";

    public static final String FUNC_REGISTRALOTTO = "registraLotto";

    public static final String FUNC_VERIFICALOTTO = "verificaLotto";

    public static final Event LOTTOREGISTRATO_EVENT = new Event("LottoRegistrato", 
            Arrays.<TypeReference<?>>asList(new TypeReference<Utf8String>(true) {}, new TypeReference<Utf8String>() {}, new TypeReference<Bytes32>() {}, new TypeReference<Uint256>() {}, new TypeReference<Address>(true) {}));
    ;

    @Deprecated
    protected LottoRegistry(String contractAddress, Web3j web3j, Credentials credentials, BigInteger gasPrice, BigInteger gasLimit) {
        super(BINARY, contractAddress, web3j, credentials, gasPrice, gasLimit);
    }

    protected LottoRegistry(String contractAddress, Web3j web3j, Credentials credentials, ContractGasProvider contractGasProvider) {
        super(BINARY, contractAddress, web3j, credentials, contractGasProvider);
    }

    @Deprecated
    protected LottoRegistry(String contractAddress, Web3j web3j, TransactionManager transactionManager, BigInteger gasPrice, BigInteger gasLimit) {
        super(BINARY, contractAddress, web3j, transactionManager, gasPrice, gasLimit);
    }

    protected LottoRegistry(String contractAddress, Web3j web3j, TransactionManager transactionManager, ContractGasProvider contractGasProvider) {
        super(BINARY, contractAddress, web3j, transactionManager, contractGasProvider);
    }

    public static List<LottoRegistratoEventResponse> getLottoRegistratoEvents(TransactionReceipt transactionReceipt) {
        List<Contract.EventValuesWithLog> valueList = staticExtractEventParametersWithLog(LOTTOREGISTRATO_EVENT, transactionReceipt);
        ArrayList<LottoRegistratoEventResponse> responses = new ArrayList<LottoRegistratoEventResponse>(valueList.size());
        for (Contract.EventValuesWithLog eventValues : valueList) {
            LottoRegistratoEventResponse typedResponse = new LottoRegistratoEventResponse();
            typedResponse.log = eventValues.getLog();
            typedResponse.codiceLottoIndexed = (byte[]) eventValues.getIndexedValues().get(0).getValue();
            typedResponse.produttore = (String) eventValues.getIndexedValues().get(1).getValue();
            typedResponse.codiceLotto = (String) eventValues.getNonIndexedValues().get(0).getValue();
            typedResponse.hashDati = (byte[]) eventValues.getNonIndexedValues().get(1).getValue();
            typedResponse.timestamp = (BigInteger) eventValues.getNonIndexedValues().get(2).getValue();
            responses.add(typedResponse);
        }
        return responses;
    }

    public static LottoRegistratoEventResponse getLottoRegistratoEventFromLog(Log log) {
        Contract.EventValuesWithLog eventValues = staticExtractEventParametersWithLog(LOTTOREGISTRATO_EVENT, log);
        LottoRegistratoEventResponse typedResponse = new LottoRegistratoEventResponse();
        typedResponse.log = log;
        typedResponse.codiceLottoIndexed = (byte[]) eventValues.getIndexedValues().get(0).getValue();
        typedResponse.produttore = (String) eventValues.getIndexedValues().get(1).getValue();
        typedResponse.codiceLotto = (String) eventValues.getNonIndexedValues().get(0).getValue();
        typedResponse.hashDati = (byte[]) eventValues.getNonIndexedValues().get(1).getValue();
        typedResponse.timestamp = (BigInteger) eventValues.getNonIndexedValues().get(2).getValue();
        return typedResponse;
    }

    public Flowable<LottoRegistratoEventResponse> lottoRegistratoEventFlowable(EthFilter filter) {
        return web3j.ethLogFlowable(filter).map(log -> getLottoRegistratoEventFromLog(log));
    }

    public Flowable<LottoRegistratoEventResponse> lottoRegistratoEventFlowable(DefaultBlockParameter startBlock, DefaultBlockParameter endBlock) {
        EthFilter filter = new EthFilter(startBlock, endBlock, getContractAddress());
        filter.addSingleTopic(EventEncoder.encode(LOTTOREGISTRATO_EVENT));
        return lottoRegistratoEventFlowable(filter);
    }

    public RemoteFunctionCall<TransactionReceipt> registraLotto(String codiceLotto, byte[] hashDati) {
        final Function function = new Function(
                FUNC_REGISTRALOTTO, 
                Arrays.<Type>asList(new org.web3j.abi.datatypes.Utf8String(codiceLotto), 
                new org.web3j.abi.datatypes.generated.Bytes32(hashDati)), 
                Collections.<TypeReference<?>>emptyList());
        return executeRemoteCallTransaction(function);
    }

    public RemoteFunctionCall<Tuple4<byte[], BigInteger, String, Boolean>> verificaLotto(String codiceLotto) {
        final Function function = new Function(FUNC_VERIFICALOTTO, 
                Arrays.<Type>asList(new org.web3j.abi.datatypes.Utf8String(codiceLotto)), 
                Arrays.<TypeReference<?>>asList(new TypeReference<Bytes32>() {}, new TypeReference<Uint256>() {}, new TypeReference<Address>() {}, new TypeReference<Bool>() {}));
        return new RemoteFunctionCall<Tuple4<byte[], BigInteger, String, Boolean>>(function,
                new Callable<Tuple4<byte[], BigInteger, String, Boolean>>() {
                    @Override
                    public Tuple4<byte[], BigInteger, String, Boolean> call() throws Exception {
                        List<Type> results = executeCallMultipleValueReturn(function);
                        return new Tuple4<byte[], BigInteger, String, Boolean>(
                                (byte[]) results.get(0).getValue(), 
                                (BigInteger) results.get(1).getValue(), 
                                (String) results.get(2).getValue(), 
                                (Boolean) results.get(3).getValue());
                    }
                });
    }

    @Deprecated
    public static LottoRegistry load(String contractAddress, Web3j web3j, Credentials credentials, BigInteger gasPrice, BigInteger gasLimit) {
        return new LottoRegistry(contractAddress, web3j, credentials, gasPrice, gasLimit);
    }

    @Deprecated
    public static LottoRegistry load(String contractAddress, Web3j web3j, TransactionManager transactionManager, BigInteger gasPrice, BigInteger gasLimit) {
        return new LottoRegistry(contractAddress, web3j, transactionManager, gasPrice, gasLimit);
    }

    public static LottoRegistry load(String contractAddress, Web3j web3j, Credentials credentials, ContractGasProvider contractGasProvider) {
        return new LottoRegistry(contractAddress, web3j, credentials, contractGasProvider);
    }

    public static LottoRegistry load(String contractAddress, Web3j web3j, TransactionManager transactionManager, ContractGasProvider contractGasProvider) {
        return new LottoRegistry(contractAddress, web3j, transactionManager, contractGasProvider);
    }

    public static RemoteCall<LottoRegistry> deploy(Web3j web3j, Credentials credentials, ContractGasProvider contractGasProvider) {
        return deployRemoteCall(LottoRegistry.class, web3j, credentials, contractGasProvider, BINARY, "");
    }

    @Deprecated
    public static RemoteCall<LottoRegistry> deploy(Web3j web3j, Credentials credentials, BigInteger gasPrice, BigInteger gasLimit) {
        return deployRemoteCall(LottoRegistry.class, web3j, credentials, gasPrice, gasLimit, BINARY, "");
    }

    public static RemoteCall<LottoRegistry> deploy(Web3j web3j, TransactionManager transactionManager, ContractGasProvider contractGasProvider) {
        return deployRemoteCall(LottoRegistry.class, web3j, transactionManager, contractGasProvider, BINARY, "");
    }

    @Deprecated
    public static RemoteCall<LottoRegistry> deploy(Web3j web3j, TransactionManager transactionManager, BigInteger gasPrice, BigInteger gasLimit) {
        return deployRemoteCall(LottoRegistry.class, web3j, transactionManager, gasPrice, gasLimit, BINARY, "");
    }

    public static class LottoRegistratoEventResponse extends BaseEventResponse {
        public byte[] codiceLottoIndexed;

        public String produttore;

        public String codiceLotto;

        public byte[] hashDati;

        public BigInteger timestamp;
    }
}
