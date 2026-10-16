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
import org.web3j.abi.datatypes.Event;
import org.web3j.abi.datatypes.Function;
import org.web3j.abi.datatypes.Type;
import org.web3j.abi.datatypes.Utf8String;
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
import org.web3j.tuples.generated.Tuple6;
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
public class CheeseChain extends Contract {
    public static final String BINARY = "6080604052348015600e575f5ffd5b506109488061001c5f395ff3fe608060405234801561000f575f5ffd5b5060043610610034575f3560e01c8063360d438e146100385780639c8aa23e1461004d575b5f5ffd5b61004b6100463660046105fc565b61007b565b005b61006061005b3660046106b5565b610223565b6040516100729695949392919061071d565b60405180910390f35b5f8460405161008a919061078d565b90815260405190819003602001902080546100a4906107a3565b1590506100f85760405162461bcd60e51b815260206004820152601d60248201527f4572726f72653a204c6f74746f20676961207265676973747261746f2100000060448201526064015b60405180910390fd5b6040518060c00160405280858152602001848152602001838152602001828152602001428152602001336001600160a01b03168152505f8560405161013d919061078d565b9081526040519081900360200190208151819061015a9082610832565b506020820151600182019061016f9082610832565b50604082015160028201906101849082610832565b50606082015160038201906101999082610832565b506080820151600482015560a090910151600590910180546001600160a01b0319166001600160a01b0390921691909117905560405133906101dc90869061078d565b60405180910390207f01c82417464b803cd417adb93521bb9fd149703bcbadc3cba7e194f55440e6bf85426040516102159291906108f1565b60405180910390a350505050565b6060806060805f5f5f5f8860405161023b919061078d565b9081526040519081900360200190208054610255906107a3565b9050116102a45760405162461bcd60e51b815260206004820152601a60248201527f4572726f72653a204c6f74746f206e6f6e2074726f7661746f2100000000000060448201526064016100ef565b5f5f886040516102b4919061078d565b90815260200160405180910390206040518060c00160405290815f820180546102dc906107a3565b80601f0160208091040260200160405190810160405280929190818152602001828054610308906107a3565b80156103535780601f1061032a57610100808354040283529160200191610353565b820191905f5260205f20905b81548152906001019060200180831161033657829003601f168201915b5050505050815260200160018201805461036c906107a3565b80601f0160208091040260200160405190810160405280929190818152602001828054610398906107a3565b80156103e35780601f106103ba576101008083540402835291602001916103e3565b820191905f5260205f20905b8154815290600101906020018083116103c657829003601f168201915b505050505081526020016002820180546103fc906107a3565b80601f0160208091040260200160405190810160405280929190818152602001828054610428906107a3565b80156104735780601f1061044a57610100808354040283529160200191610473565b820191905f5260205f20905b81548152906001019060200180831161045657829003601f168201915b5050505050815260200160038201805461048c906107a3565b80601f01602080910402602001604051908101604052809291908181526020018280546104b8906107a3565b80156105035780601f106104da57610100808354040283529160200191610503565b820191905f5260205f20905b8154815290600101906020018083116104e657829003601f168201915b505050918352505060048201546020808301919091526005909201546001600160a01b0316604091820152825191830151908301516060840151608085015160a090950151939d929c50909a509850919650945092505050565b634e487b7160e01b5f52604160045260245ffd5b5f82601f830112610580575f5ffd5b813567ffffffffffffffff81111561059a5761059a61055d565b604051601f8201601f19908116603f0116810167ffffffffffffffff811182821017156105c9576105c961055d565b6040528181528382016020018510156105e0575f5ffd5b816020850160208301375f918101602001919091529392505050565b5f5f5f5f6080858703121561060f575f5ffd5b843567ffffffffffffffff811115610625575f5ffd5b61063187828801610571565b945050602085013567ffffffffffffffff81111561064d575f5ffd5b61065987828801610571565b935050604085013567ffffffffffffffff811115610675575f5ffd5b61068187828801610571565b925050606085013567ffffffffffffffff81111561069d575f5ffd5b6106a987828801610571565b91505092959194509250565b5f602082840312156106c5575f5ffd5b813567ffffffffffffffff8111156106db575f5ffd5b6106e784828501610571565b949350505050565b5f81518084528060208401602086015e5f602082860101526020601f19601f83011685010191505092915050565b60c081525f61072f60c08301896106ef565b828103602084015261074181896106ef565b9050828103604084015261075581886106ef565b9050828103606084015261076981876106ef565b608084019590955250506001600160a01b039190911660a090910152949350505050565b5f82518060208501845e5f920191825250919050565b600181811c908216806107b757607f821691505b6020821081036107d557634e487b7160e01b5f52602260045260245ffd5b50919050565b601f82111561082d578282111561082d57805f5260205f20601f840160051c602085101561080657505f5b90810190601f840160051c035f5b81811015610829575f83820155600101610814565b5050505b505050565b815167ffffffffffffffff81111561084c5761084c61055d565b6108608161085a84546107a3565b846107db565b6020601f821160018114610892575f831561087b5750848201515b5f19600385901b1c1916600184901b1784556108ea565b5f84815260208120601f198516915b828110156108c157878501518255602094850194600190920191016108a1565b50848210156108de57868401515f19600387901b60f8161c191681555b505060018360011b0184555b5050505050565b604081525f61090360408301856106ef565b9050826020830152939250505056fea2646970667358221220903273c9809de4b268ceb6719d92ab145415b5d373d3670234e76928bd82ce5664736f6c63430008230033";

    public static final String FUNC_REGISTRALOTTO = "registraLotto";

    public static final String FUNC_VERIFICALOTTO = "verificaLotto";

    public static final Event LOTTOREGISTRATO_EVENT = new Event("LottoRegistrato", 
            Arrays.<TypeReference<?>>asList(new TypeReference<Utf8String>(true) {}, new TypeReference<Utf8String>() {}, new TypeReference<Uint256>() {}, new TypeReference<Address>(true) {}));
    ;

    @Deprecated
    protected CheeseChain(String contractAddress, Web3j web3j, Credentials credentials, BigInteger gasPrice, BigInteger gasLimit) {
        super(BINARY, contractAddress, web3j, credentials, gasPrice, gasLimit);
    }

    protected CheeseChain(String contractAddress, Web3j web3j, Credentials credentials, ContractGasProvider contractGasProvider) {
        super(BINARY, contractAddress, web3j, credentials, contractGasProvider);
    }

    @Deprecated
    protected CheeseChain(String contractAddress, Web3j web3j, TransactionManager transactionManager, BigInteger gasPrice, BigInteger gasLimit) {
        super(BINARY, contractAddress, web3j, transactionManager, gasPrice, gasLimit);
    }

    protected CheeseChain(String contractAddress, Web3j web3j, TransactionManager transactionManager, ContractGasProvider contractGasProvider) {
        super(BINARY, contractAddress, web3j, transactionManager, contractGasProvider);
    }

    public static List<LottoRegistratoEventResponse> getLottoRegistratoEvents(TransactionReceipt transactionReceipt) {
        List<Contract.EventValuesWithLog> valueList = staticExtractEventParametersWithLog(LOTTOREGISTRATO_EVENT, transactionReceipt);
        ArrayList<LottoRegistratoEventResponse> responses = new ArrayList<LottoRegistratoEventResponse>(valueList.size());
        for (Contract.EventValuesWithLog eventValues : valueList) {
            LottoRegistratoEventResponse typedResponse = new LottoRegistratoEventResponse();
            typedResponse.log = eventValues.getLog();
            typedResponse.codiceLotto = (byte[]) eventValues.getIndexedValues().get(0).getValue();
            typedResponse.produttore = (String) eventValues.getIndexedValues().get(1).getValue();
            typedResponse.nomeProdotto = (String) eventValues.getNonIndexedValues().get(0).getValue();
            typedResponse.timestamp = (BigInteger) eventValues.getNonIndexedValues().get(1).getValue();
            responses.add(typedResponse);
        }
        return responses;
    }

    public static LottoRegistratoEventResponse getLottoRegistratoEventFromLog(Log log) {
        Contract.EventValuesWithLog eventValues = staticExtractEventParametersWithLog(LOTTOREGISTRATO_EVENT, log);
        LottoRegistratoEventResponse typedResponse = new LottoRegistratoEventResponse();
        typedResponse.log = log;
        typedResponse.codiceLotto = (byte[]) eventValues.getIndexedValues().get(0).getValue();
        typedResponse.produttore = (String) eventValues.getIndexedValues().get(1).getValue();
        typedResponse.nomeProdotto = (String) eventValues.getNonIndexedValues().get(0).getValue();
        typedResponse.timestamp = (BigInteger) eventValues.getNonIndexedValues().get(1).getValue();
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

    public RemoteFunctionCall<TransactionReceipt> registraLotto(String _codiceLotto, String _nomeProdotto, String _dataProduzione, String _dettagli) {
        final Function function = new Function(
                FUNC_REGISTRALOTTO, 
                Arrays.<Type>asList(new org.web3j.abi.datatypes.Utf8String(_codiceLotto), 
                new org.web3j.abi.datatypes.Utf8String(_nomeProdotto), 
                new org.web3j.abi.datatypes.Utf8String(_dataProduzione), 
                new org.web3j.abi.datatypes.Utf8String(_dettagli)), 
                Collections.<TypeReference<?>>emptyList());
        return executeRemoteCallTransaction(function);
    }

    public RemoteFunctionCall<Tuple6<String, String, String, String, BigInteger, String>> verificaLotto(String _codiceLotto) {
        final Function function = new Function(FUNC_VERIFICALOTTO, 
                Arrays.<Type>asList(new org.web3j.abi.datatypes.Utf8String(_codiceLotto)), 
                Arrays.<TypeReference<?>>asList(new TypeReference<Utf8String>() {}, new TypeReference<Utf8String>() {}, new TypeReference<Utf8String>() {}, new TypeReference<Utf8String>() {}, new TypeReference<Uint256>() {}, new TypeReference<Address>() {}));
        return new RemoteFunctionCall<Tuple6<String, String, String, String, BigInteger, String>>(function,
                new Callable<Tuple6<String, String, String, String, BigInteger, String>>() {
                    @Override
                    public Tuple6<String, String, String, String, BigInteger, String> call() throws Exception {
                        List<Type> results = executeCallMultipleValueReturn(function);
                        return new Tuple6<String, String, String, String, BigInteger, String>(
                                (String) results.get(0).getValue(), 
                                (String) results.get(1).getValue(), 
                                (String) results.get(2).getValue(), 
                                (String) results.get(3).getValue(), 
                                (BigInteger) results.get(4).getValue(), 
                                (String) results.get(5).getValue());
                    }
                });
    }

    @Deprecated
    public static CheeseChain load(String contractAddress, Web3j web3j, Credentials credentials, BigInteger gasPrice, BigInteger gasLimit) {
        return new CheeseChain(contractAddress, web3j, credentials, gasPrice, gasLimit);
    }

    @Deprecated
    public static CheeseChain load(String contractAddress, Web3j web3j, TransactionManager transactionManager, BigInteger gasPrice, BigInteger gasLimit) {
        return new CheeseChain(contractAddress, web3j, transactionManager, gasPrice, gasLimit);
    }

    public static CheeseChain load(String contractAddress, Web3j web3j, Credentials credentials, ContractGasProvider contractGasProvider) {
        return new CheeseChain(contractAddress, web3j, credentials, contractGasProvider);
    }

    public static CheeseChain load(String contractAddress, Web3j web3j, TransactionManager transactionManager, ContractGasProvider contractGasProvider) {
        return new CheeseChain(contractAddress, web3j, transactionManager, contractGasProvider);
    }

    public static RemoteCall<CheeseChain> deploy(Web3j web3j, Credentials credentials, ContractGasProvider contractGasProvider) {
        return deployRemoteCall(CheeseChain.class, web3j, credentials, contractGasProvider, BINARY, "");
    }

    @Deprecated
    public static RemoteCall<CheeseChain> deploy(Web3j web3j, Credentials credentials, BigInteger gasPrice, BigInteger gasLimit) {
        return deployRemoteCall(CheeseChain.class, web3j, credentials, gasPrice, gasLimit, BINARY, "");
    }

    public static RemoteCall<CheeseChain> deploy(Web3j web3j, TransactionManager transactionManager, ContractGasProvider contractGasProvider) {
        return deployRemoteCall(CheeseChain.class, web3j, transactionManager, contractGasProvider, BINARY, "");
    }

    @Deprecated
    public static RemoteCall<CheeseChain> deploy(Web3j web3j, TransactionManager transactionManager, BigInteger gasPrice, BigInteger gasLimit) {
        return deployRemoteCall(CheeseChain.class, web3j, transactionManager, gasPrice, gasLimit, BINARY, "");
    }

    public static class LottoRegistratoEventResponse extends BaseEventResponse {
        public byte[] codiceLotto;

        public String produttore;

        public String nomeProdotto;

        public BigInteger timestamp;
    }
}
