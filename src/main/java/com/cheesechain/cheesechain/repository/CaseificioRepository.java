package com.cheesechain.cheesechain.repository;

import com.cheesechain.cheesechain.model.Caseificio;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Repository Spring Data JPA per la gestione dei caseifici.
 */
public interface CaseificioRepository extends JpaRepository<Caseificio, Long> {

    Optional<Caseificio> findByEmail(String email);

    boolean existsByEmail(String email);
}
