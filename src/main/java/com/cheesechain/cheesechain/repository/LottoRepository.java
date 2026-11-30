package com.cheesechain.cheesechain.repository;

import com.cheesechain.cheesechain.model.Lotto;
import com.cheesechain.cheesechain.model.StatoNotarizzazione;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repository Spring Data JPA per la gestione dei lotti caseari.
 */
public interface LottoRepository extends JpaRepository<Lotto, Long> {

    Optional<Lotto> findByCodiceLotto(String codiceLotto);

    boolean existsByCodiceLotto(String codiceLotto);

    List<Lotto> findByCaseificioIdOrderByCreatedAtDesc(Long caseificioId);

    List<Lotto> findByCaseificioIdAndStato(Long caseificioId, StatoNotarizzazione stato);

    long countByCaseificioIdAndCreatedAtBetween(Long caseificioId, LocalDateTime inizio, LocalDateTime fine);
}
