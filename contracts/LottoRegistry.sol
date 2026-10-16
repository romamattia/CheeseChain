// SPDX-License-Identifier: MIT
pragma solidity ^0.8.20;

/**
 * @title LottoRegistry
 * @dev Contratto intelligente per la registrazione e la verifica immutabile dei lotti di formaggio (CheeseChain).
 */
contract LottoRegistry {

    // Struttura che rappresenta le informazioni registrate on-chain per ciascun lotto
    struct LottoInfo {
        bytes32 hashDati;     // Impronta crittografica dei dettagli del lotto
        uint256 timestamp;    // Timestamp di blocco della transazione
        address produttore;   // Indirizzo del wallet Web3 del produttore
        bool esiste;          // Flag di verifica esistenza
    }

    // Mapping univoco: codiceLotto (es. "LOTTO-2026-001") => LottoInfo
    mapping(string => LottoInfo) private lotti;

    // Evento emesso quando un nuovo lotto viene salvato sulla blockchain
    event LottoRegistrato(
        string indexed codiceLottoIndexed,
        string codiceLotto,
        bytes32 hashDati,
        uint256 timestamp,
        address indexed produttore
    );

    /**
     * @dev Registra un nuovo lotto sulla blockchain.
     * @param codiceLotto Identificativo univoco del lotto (es. "LOTTO-2026-001")
     * @param hashDati Impronta digitale crittografica dei dettagli del lotto (bytes32)
     */
    function registraLotto(string memory codiceLotto, bytes32 hashDati) public {
        require(!lotti[codiceLotto].esiste, "Errore: Lotto gia registrato sulla blockchain!");
        require(bytes(codiceLotto).length > 0, "Errore: Il codice lotto non puo essere vuoto!");

        lotti[codiceLotto] = LottoInfo({
            hashDati: hashDati,
            timestamp: block.timestamp,
            produttore: msg.sender,
            esiste: true
        });

        emit LottoRegistrato(
            codiceLotto,
            codiceLotto,
            hashDati,
            block.timestamp,
            msg.sender
        );
    }

    /**
     * @dev Restituisce le informazioni di un lotto salvato in blockchain.
     * @param codiceLotto Identificativo univoco del lotto
     */
    function verificaLotto(string memory codiceLotto)
        public
        view
        returns (bytes32 hashDati, uint256 timestamp, address produttore, bool esiste)
    {
        LottoInfo memory lotto = lotti[codiceLotto];
        return (lotto.hashDati, lotto.timestamp, lotto.produttore, lotto.esiste);
    }
}