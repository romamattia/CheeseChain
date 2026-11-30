package com.cheesechain.cheesechain.repository;

import com.cheesechain.cheesechain.model.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Repository Spring Data JPA per i log di audit di sicurezza.
 */
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    List<AuditLog> findByCaseificioIdOrderByTimestampDesc(Long caseificioId);

    List<AuditLog> findByCaseificioIdOrderByTimestampDescIdDesc(Long caseificioId);
}
