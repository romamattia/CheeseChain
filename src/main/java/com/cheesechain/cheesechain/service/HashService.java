package com.cheesechain.cheesechain.service;

import com.cheesechain.cheesechain.model.Lotto;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Servizio per il calcolo deterministico dell'impronta SHA-256 dei lotti caseari (FR-S1, FR-S5).
 * Garantisce che l'hash generato in fase B2B coincida con il ricalcolo in verifica B2C.
 */
@Service
public class HashService {

    private static final String SHA_256 = "SHA-256";

    /**
     * Costruisce la stringa canonica UTF-8:
     * codiceLotto|tipoFormaggio|YYYY-MM-DD|quantitaKg(2 decimali Locale.US)|note(vuota se null)|caseificioId
     */
    public String costruisciStringaCanonica(Lotto lotto) {
        if (lotto == null) {
            throw new IllegalArgumentException("Il lotto non può essere nullo");
        }
        if (lotto.getCodiceLotto() == null || lotto.getTipoFormaggio() == null
                || lotto.getDataProduzione() == null || lotto.getQuantitaKg() == null
                || lotto.getCaseificio() == null || lotto.getCaseificio().getId() == null) {
            throw new IllegalArgumentException("Campi obbligatori del lotto mancanti per il calcolo dell'hash");
        }

        String dataIso = DateTimeFormatter.ISO_LOCAL_DATE.format(lotto.getDataProduzione());
        String quantitaFormattata = String.format(Locale.US, "%.2f", lotto.getQuantitaKg());
        String noteCanoniche = lotto.getNote() == null ? "" : lotto.getNote();

        return lotto.getCodiceLotto()
                + "|" + lotto.getTipoFormaggio()
                + "|" + dataIso
                + "|" + quantitaFormattata
                + "|" + noteCanoniche
                + "|" + lotto.getCaseificio().getId();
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
}
