package com.cheesechain.cheesechain.service;

import com.cheesechain.cheesechain.model.Lotto;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

@Service
public class HashService {

    /**
     * Calcola l'hash SHA-256 dei dati del lotto per la notarizzazione blockchain.
     */
    public String calcolaHashLotto(Lotto lotto) {
        // Concatenazione deterministica dei dati chiave del lotto
        String datiRappresentativi = String.format("%s|%s|%s|%.2f|%s",
                lotto.getCodiceLotto(),
                lotto.getTipoFormaggio(),
                lotto.getDataProduzione() != null ? lotto.getDataProduzione().toString() : "",
                lotto.getQuantitaKg() != null ? lotto.getQuantitaKg() : 0.0,
                lotto.getNote() != null ? lotto.getNote() : ""
        );

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encodedhash = digest.digest(datiRappresentativi.getBytes(StandardCharsets.UTF_8));
            return bytesToHex(encodedhash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("Errore nell'algoritmo di hashing SHA-256", e);
        }
    }

    private String bytesToHex(byte[] hash) {
        StringBuilder hexString = new StringBuilder(2 * hash.length);
        for (byte b : hash) {
            String hex = Integer.toHexString(0xff & b);
            if (hex.length() == 1) {
                hexString.append('0');
            }
            hexString.append(hex);
        }
        return hexString.toString();
    }
}