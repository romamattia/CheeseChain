package com.cheesechain.cheesechain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

import org.hibernate.annotations.Immutable;

import java.time.LocalDateTime;

/**
 * Entità JPA per il registro di audit di sicurezza (2FA, KMS, notarizzazioni).
 * È append-only: nessun setter e Hibernate ignora ogni modifica (@Immutable).
 * Su PostgreSQL la stessa regola è imposta dal trigger in docs/postgres-audit-trigger.sql.
 */
@Entity
@Table(name = "audit_logs")
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;

    @Column(name = "caseificio_id", nullable = false)
    private Long caseificioId;

    @Column(name = "codice_lotto", length = 64)
    private String codiceLotto;

    @Column(nullable = false, length = 64)
    private String azione;

    @Column(nullable = false, length = 20)
    private String esito;

    @Column(name = "wallet_address", length = 42)
    private String walletAddress;

    @Column(name = "tx_hash", length = 66)
    private String txHash;

    @Column(nullable = false, updatable = false)
    private LocalDateTime timestamp;

    @PrePersist
    protected void onCreate() {
        if (this.timestamp == null) {
            this.timestamp = LocalDateTime.now();
        }
    }
}
