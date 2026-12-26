package com.cheesechain.cheesechain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Entità JPA che rappresenta un lotto caseario certificato e notarizzato.
 */
@Entity
@Table(name = "lotti")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(exclude = "caseificio")
public class Lotto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;

    @Column(name = "codice_lotto", nullable = false, unique = true, length = 64)
    private String codiceLotto;

    @Column(name = "tipo_formaggio", nullable = false, length = 120)
    private String tipoFormaggio;

    @Column(name = "data_produzione", nullable = false)
    private LocalDate dataProduzione;

    @Column(name = "quantita_kg", nullable = false, precision = 12, scale = 2)
    private BigDecimal quantitaKg;

    @Column(length = 1000)
    private String note;

    /** Copia della ragione sociale alla creazione: entra nell'hash e non cambia se l'anagrafica viene aggiornata. */
    @Column(name = "produttore_ragione_sociale", nullable = false)
    private String produttoreRagioneSociale;

    /** Copia della località alla creazione, anch'essa inclusa nell'hash. */
    @Column(name = "produttore_localita", length = 120)
    private String produttoreLocalita;

    @Column(name = "data_hash_sha256", nullable = false, length = 64)
    private String dataHashSha256;

    @Column(name = "tx_hash", length = 66)
    private String txHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private StatoNotarizzazione stato = StatoNotarizzazione.PENDING_ONCHAIN;

    @Column(name = "gas_used", precision = 38, scale = 0)
    private BigInteger gasUsed;

    @Column(name = "gas_cost_eur", precision = 12, scale = 6)
    private BigDecimal gasCostEur;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "caseificio_id", nullable = false)
    private Caseificio caseificio;

    @PrePersist
    protected void onCreate() {
        if (this.stato == null) {
            this.stato = StatoNotarizzazione.PENDING_ONCHAIN;
        }
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
