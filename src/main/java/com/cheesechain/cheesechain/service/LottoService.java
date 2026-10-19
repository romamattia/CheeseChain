package com.cheesechain.cheesechain.service;

import com.cheesechain.cheesechain.model.Lotto;
import com.cheesechain.cheesechain.repository.LottoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class LottoService {

    @Autowired
    private LottoRepository lottoRepository;

    @Autowired
    private HashService hashService;

    @Autowired
    private BlockchainService blockchainService;

    public List<Lotto> getAllLotti() {
        return lottoRepository.findAll();
    }

    public Optional<Lotto> getLottoByCodice(String codiceLotto) {
        return lottoRepository.findByCodiceLotto(codiceLotto);
    }

    public Lotto salvaLotto(Lotto lotto) {
        // 1. Calcola l'hash SHA-256 dei dati identificativi del lotto
        String hashDati = hashService.calcolaHashLotto(lotto);
        System.out.println(">>> [HASH SHA-256] Imprenta digitale generata: " + hashDati);

        // 2. Registra l'hash sulla Blockchain (reale o simulata)
        String txHash = blockchainService.registraLottoOnChain(lotto.getCodiceLotto(), hashDati);
        lotto.setBlockchainTransactionHash(txHash);

        // 3. Salva l'entita completa nel Database PostgreSQL
        return lottoRepository.save(lotto);
    }
}