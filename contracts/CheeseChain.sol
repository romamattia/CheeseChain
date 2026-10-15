// SPDX-License-Identifier: MIT
pragma solidity ^0.8.20;

/**
 * @title CheeseChain
 * @dev Registra e certifica i lotti di formaggio artigianale in modo immutabile sulla blockchain.
 */
contract CheeseChain {

    // Struttura dati per rappresentare un singolo lotto di formaggio
    struct Lotto {
        string codiceLotto;     // es. "LOTTO-2026-001"
        string nomeProdotto;    // es. "Caciotta Stagionata"
        string dataProduzione;  // es. "2026-10-15"
        string dettagli;        // es. "100% Latte vaccino locale"
        uint256 timestamp;      // orario esatto di registrazione su blockchain
        address produttore;     // indirizzo del wallet che ha registrato il lotto
    }

    // Mapping che associa ad ogni codiceLotto la sua struttura Lotto
    mapping(string => Lotto) private lotti;

    // Evento emesso ogni volta che un nuovo lotto viene certificato
    event LottoRegistrato(
        string indexed codiceLotto,
        string nomeProdotto,
        uint256 timestamp,
        address indexed produttore
    );

    /**
     * @dev Registra un nuovo lotto di formaggio.
     */
    function registraLotto(
        string memory _codiceLotto,
        string memory _nomeProdotto,
        string memory _dataProduzione,
        string memory _dettagli
    ) public {
        // Verifica che il lotto non sia già stato registrato prima
        require(bytes(lotti[_codiceLotto].codiceLotto).length == 0, "Errore: Lotto gia registrato!");

        // Salvataggio nello storage della blockchain
        lotti[_codiceLotto] = Lotto({
            codiceLotto: _codiceLotto,
            nomeProdotto: _nomeProdotto,
            dataProduzione: _dataProduzione,
            dettagli: _dettagli,
            timestamp: block.timestamp,
            produttore: msg.sender
        });

        // Emissione dell'evento
        emit LottoRegistrato(_codiceLotto, _nomeProdotto, block.timestamp, msg.sender);
    }

    /**
     * @dev Funzione di sola lettura per verificare le informazioni di un lotto.
     */
    function verificaLotto(string memory _codiceLotto) public view returns (
        string memory codiceLotto,
        string memory nomeProdotto,
        string memory dataProduzione,
        string memory dettagli,
        uint256 timestamp,
        address produttore
    ) {
        require(bytes(lotti[_codiceLotto].codiceLotto).length > 0, "Errore: Lotto non trovato!");
        
        Lotto memory l = lotti[_codiceLotto];
        return (
            l.codiceLotto,
            l.nomeProdotto,
            l.dataProduzione,
            l.dettagli,
            l.timestamp,
            l.produttore
        );
    }
}