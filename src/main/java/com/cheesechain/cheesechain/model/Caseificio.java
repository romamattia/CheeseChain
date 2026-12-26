package com.cheesechain.cheesechain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import org.hibernate.annotations.DynamicUpdate;

import java.time.LocalDateTime;

/**
 * Entità JPA che rappresenta un caseificio registrato sulla piattaforma B2B.
 */
@Entity
@Table(name = "caseifici")
@DynamicUpdate // aggiorna solo le colonne cambiate: un cambio profilo non può sovrascrivere ultimoStepTotp
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(exclude = {"passwordHash", "totpSecret", "encryptedPrivateKey"})
public class Caseificio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;

    @Column(name = "ragione_sociale", nullable = false)
    private String ragioneSociale;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "partita_iva", unique = true, length = 32)
    private String partitaIva;

    @Column(length = 120)
    private String localita;

    @Enumerated(EnumType.STRING)
    @Column(name = "piano_saas", nullable = false, length = 20)
    @Builder.Default
    private PianoSaaS pianoSaas = PianoSaaS.BASE;

    /** Secret TOTP cifrato in AES-256-GCM dal KmsService, mai in chiaro. */
    @Column(name = "totp_secret", length = 255)
    private String totpSecret;

    /** Ultimo intervallo TOTP (30 s) già usato: i codici di intervalli minori o uguali vengono rifiutati. */
    @Column(name = "ultimo_step_totp")
    private Long ultimoStepTotp;

    @Column(name = "totp_enabled", nullable = false)
    private boolean totpEnabled;

    @Column(name = "wallet_address", length = 42)
    private String walletAddress;

    @Column(name = "encrypted_private_key", length = 1024)
    private String encryptedPrivateKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.pianoSaas == null) {
            this.pianoSaas = PianoSaaS.BASE;
        }
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
