package com.cheesechain.cheesechain.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Entity
@Table(name = "lotti")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Lotto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String codiceLotto; // es. "LOTTO-2026-001"

    @Column(nullable = false)
    private String tipoFormaggio; // es. "Caciotta Stagionata"

    @Column(nullable = false)
    private LocalDate dataProduzione;

    private Double quantitaKg;

    private String note;

    // Hash della transazione memorizzato sulla Blockchain
    private String blockchainTransactionHash;
}
