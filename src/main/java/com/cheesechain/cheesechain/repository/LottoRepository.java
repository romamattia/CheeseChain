package com.cheesechain.cheesechain.repository;

import com.cheesechain.cheesechain.model.Lotto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface LottoRepository extends JpaRepository<Lotto, Long> {

    // Metodo personalizzato per cercare un lotto dal suo codice univoco
    Optional<Lotto> findByCodiceLotto(String codiceLotto);
}