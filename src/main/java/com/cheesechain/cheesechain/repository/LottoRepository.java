package com.cheesechain.cheesechain.repository;

import com.cheesechain.cheesechain.model.Lotto;
import com.cheesechain.cheesechain.model.StatoNotarizzazione;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repository Spring Data JPA per la gestione dei lotti caseari.
 */
public interface LottoRepository extends JpaRepository<Lotto, Long> {

    Optional<Lotto> findByCodiceLotto(String codiceLotto);

    @Query("""
            SELECT l FROM Lotto l
            JOIN FETCH l.caseificio
            WHERE l.codiceLotto = :codiceLotto
            """)
    Optional<Lotto> findWithCaseificioByCodiceLotto(@Param("codiceLotto") String codiceLotto);

    Optional<Lotto> findByCodiceLottoAndCaseificioId(String codiceLotto, Long caseificioId);

    boolean existsByCodiceLotto(String codiceLotto);

    List<Lotto> findByCaseificioIdOrderByCreatedAtDesc(Long caseificioId);

    List<Lotto> findByCaseificioIdOrderByCreatedAtDescIdDesc(Long caseificioId);

    @Query("""
            SELECT l FROM Lotto l
            WHERE l.caseificio.id = :caseificioId
              AND (LOWER(l.codiceLotto) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(l.tipoFormaggio) LIKE LOWER(CONCAT('%', :q, '%')))
            ORDER BY l.createdAt DESC, l.id DESC
            """)
    List<Lotto> searchByCaseificioId(@Param("caseificioId") Long caseificioId, @Param("q") String q);

    List<Lotto> findByCaseificioIdAndStato(Long caseificioId, StatoNotarizzazione stato);

    List<Lotto> findByCaseificioIdAndCreatedAtBetweenOrderByCreatedAtDescIdDesc(
            Long caseificioId,
            LocalDateTime inizio,
            LocalDateTime fine
    );

    long countByCaseificioIdAndCreatedAtBetween(Long caseificioId, LocalDateTime inizio, LocalDateTime fine);
}
