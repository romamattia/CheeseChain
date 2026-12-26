// SPDX-License-Identifier: MIT
pragma solidity ^0.8.19;

/**
 * @title CheeseChainRegistry
 * @dev Registro on-chain per la notarizzazione immutabile dei lotti caseari.
 */
contract CheeseChainRegistry {

    struct RecordLotto {
        bytes32 hashDati;
        uint256 timestamp;
        address produttore;
        bool exists;
    }

    // Ogni produttore ha il proprio registro: nessuno può occupare i codici lotto di un altro indirizzo.
    mapping(address => mapping(string => RecordLotto)) private lotti;

    event LottoNotarizzato(
        string indexed codiceLotto,
        bytes32 hashDati,
        uint256 timestamp,
        address indexed produttore
    );

    /**
     * @dev Registra l'impronta crittografica SHA-256 di un lotto in modo immutabile,
     *      nel registro dell'indirizzo che firma la transazione (msg.sender).
     * @param _codiceLotto Identificativo univoco del lotto (es. LOTTO-2026-001).
     * @param _hashDati Digest SHA-256 (32 byte) dei metadati canonici del lotto.
     */
    function registraLotto(string calldata _codiceLotto, bytes32 _hashDati) external {
        require(bytes(_codiceLotto).length > 0, "Codice lotto obbligatorio");
        require(_hashDati != bytes32(0), "Hash dati obbligatorio");
        require(!lotti[msg.sender][_codiceLotto].exists, "Lotto gia notarizzato");

        lotti[msg.sender][_codiceLotto] = RecordLotto({
            hashDati: _hashDati,
            timestamp: block.timestamp,
            produttore: msg.sender,
            exists: true
        });

        emit LottoNotarizzato(_codiceLotto, _hashDati, block.timestamp, msg.sender);
    }

    /**
     * @dev Recupera i dati di notarizzazione di un lotto per la verifica B2C.
     * @param _produttore Indirizzo del wallet del produttore che ha firmato la notarizzazione.
     * @param _codiceLotto Identificativo del lotto nel registro di quel produttore.
     */
    function getLottoHash(address _produttore, string calldata _codiceLotto)
        external
        view
        returns (
            bytes32 hashDati,
            uint256 timestamp,
            address produttore,
            bool exists
        )
    {
        RecordLotto memory record = lotti[_produttore][_codiceLotto];
        return (record.hashDati, record.timestamp, record.produttore, record.exists);
    }
}
