package com.cheesechain.cheesechain.service;

import com.cheesechain.cheesechain.model.Lotto;
import org.springframework.stereotype.Service;

import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;

/**
 * Servizio per il calcolo deterministico dell'impronta SHA-256 dei lotti caseari (FR-S1, FR-S5).
 * Garantisce che l'hash generato in fase B2B coincida con il ricalcolo in verifica B2C.
 */
@Service
public class HashService {

    private static final String SHA_256 = "SHA-256";
    private static final String VERSIONE_FORMATO = "CHEESECHAIN-v2";

    /**
     * Costruisce la stringa canonica UTF-8 (formato v2). Ogni campo è preceduto dalla propria lunghezza:
     * CHEESECHAIN-v2|14:LOTTO-2026-001|10:Mozzarella|...
     * La lunghezza rende la stringa non ambigua: spostare un "|" da un campo all'altro cambia sempre l'hash.
     * Ordine dei campi: codiceLotto, tipoFormaggio, data (YYYY-MM-DD), quantità (2 decimali), note,
     * ragione sociale e località del produttore al momento della creazione, caseificioId.
     */
    public String costruisciStringaCanonica(Lotto lotto) {
        if (lotto == null) {
            throw new IllegalArgumentException("Il lotto non può essere nullo");
        }
        if (lotto.getCodiceLotto() == null || lotto.getTipoFormaggio() == null
                || lotto.getDataProduzione() == null || lotto.getQuantitaKg() == null
                || lotto.getProduttoreRagioneSociale() == null
                || lotto.getCaseificio() == null || lotto.getCaseificio().getId() == null) {
            throw new IllegalArgumentException("Campi obbligatori del lotto mancanti per il calcolo dell'hash");
        }

        // UNNECESSARY: una quantità con più di 2 decimali è un errore, non va arrotondata in silenzio
        String quantita = lotto.getQuantitaKg().setScale(2, RoundingMode.UNNECESSARY).toPlainString();

        return VERSIONE_FORMATO
                + campo(lotto.getCodiceLotto())
                + campo(lotto.getTipoFormaggio())
                + campo(DateTimeFormatter.ISO_LOCAL_DATE.format(lotto.getDataProduzione()))
                + campo(quantita)
                + campo(lotto.getNote())
                + campo(lotto.getProduttoreRagioneSociale())
                + campo(lotto.getProduttoreLocalita())
                + campo(String.valueOf(lotto.getCaseificio().getId()));
    }

    /**
     * Calcola il digest SHA-256 sulla stringa canonica UTF-8 del lotto
     * e restituisce la rappresentazione esadecimale lowercase a 64 caratteri.
     */
    public String calcolaHashLotto(Lotto lotto) {
        String stringaCanonica = costruisciStringaCanonica(lotto);
        try {
            MessageDigest digest = MessageDigest.getInstance(SHA_256);
            byte[] hashBytes = digest.digest(stringaCanonica.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Algoritmo SHA-256 non disponibile nella JVM", e);
        }
    }

    private String campo(String valore) {
        String testo = valore == null ? "" : valore;
        return "|" + testo.length() + ":" + testo;
    }
}
