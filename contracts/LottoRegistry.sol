// SPDX-License-Identifier: MIT
pragma solidity 0.8.19;

contract LottoRegistry {

    struct LottoInfo {
        bytes32 hashDati;
        uint256 timestamp;
        address produttore;
        bool esiste;
    }

    mapping(string => LottoInfo) private lotti;

    event LottoRegistrato(
        string indexed codiceLottoIndexed,
        string codiceLotto,
        bytes32 hashDati,
        uint256 timestamp,
        address indexed produttore
    );

    function registraLotto(string memory codiceLotto, bytes32 hashDati) public {
        require(!lotti[codiceLotto].esiste, "Errore: Lotto gia registrato!");
        require(bytes(codiceLotto).length > 0, "Errore: Codice lotto vuoto!");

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

    function verificaLotto(string memory codiceLotto) 
        public 
        view 
        returns (bytes32 hashDati, uint256 timestamp, address produttore, bool esiste) 
    {
        LottoInfo memory lotto = lotti[codiceLotto];
        return (lotto.hashDati, lotto.timestamp, lotto.produttore, lotto.esiste);
    }
}