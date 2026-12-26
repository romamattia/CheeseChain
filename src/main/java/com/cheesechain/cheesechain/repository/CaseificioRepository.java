package com.cheesechain.cheesechain.repository;

import com.cheesechain.cheesechain.model.Caseificio;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/**
 * Repository Spring Data JPA per la gestione dei caseifici.
 */
public interface CaseificioRepository extends JpaRepository<Caseificio, Long> {

    Optional<Caseificio> findByEmail(String email);

    /** Legge il caseificio bloccandone la riga (SELECT ... FOR UPDATE) fino al termine della transazione. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Caseificio c WHERE c.id = :id")
    Optional<Caseificio> findByIdForUpdate(@Param("id") Long id);

    boolean existsByEmail(String email);

    boolean existsByPartitaIva(String partitaIva);

    boolean existsByPartitaIvaAndIdNot(String partitaIva, Long id);
}
