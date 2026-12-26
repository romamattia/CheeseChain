package com.cheesechain.cheesechain.service;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.web3j.crypto.ECKeyPair;
import org.web3j.crypto.Keys;
import org.web3j.utils.Numeric;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Servizio KMS (Key Management Service) custodial segregato per caseificio (NFR-S2).
 * Genera una coppia di chiavi Ethereum dedicata per ciascun caseificio e cifra
 * la chiave privata con AES-256-GCM tramite la chiave master applicativa.
 */
@Service
public class KmsService {

    private static final String AES_GCM_ALGORITHM = "AES/GCM/NoPadding";
    private static final int AES_KEY_LENGTH_BYTES = 32;
    private static final int GCM_IV_LENGTH_BYTES = 12;
    private static final int GCM_TAG_LENGTH_BITS = 128;
    private static final int PRIVATE_KEY_HEX_LENGTH = 64;

    private final String masterKeyBase64;
    private final SecureRandom secureRandom = new SecureRandom();

    @Autowired
    public KmsService(@Value("${cheesechain.kms.master-key:}") String masterKeyBase64) {
        this.masterKeyBase64 = masterKeyBase64;
    }

    /** Controlla la chiave master all'avvio: meglio non partire che fallire alla prima registrazione. */
    @PostConstruct
    void validaChiaveMaster() {
        resolveMasterKey();
    }

    /**
     * Genera un nuovo wallet Ethereum dedicato e restituisce l'indirizzo pubblico
     * insieme alla chiave privata cifrata in AES-256-GCM (Base64).
     */
    public CustodialWallet generateCustodialWallet() {
        try {
            ECKeyPair keyPair = Keys.createEcKeyPair();
            String walletAddress = Keys.toChecksumAddress("0x" + Keys.getAddress(keyPair));
            String privateKeyHex = Numeric.toHexStringNoPrefixZeroPadded(keyPair.getPrivateKey(), PRIVATE_KEY_HEX_LENGTH);
            String encryptedPrivateKey = encryptPrivateKey(privateKeyHex);
            return new CustodialWallet(walletAddress, encryptedPrivateKey);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Errore nella generazione della coppia di chiavi Ethereum", e);
        }
    }

    /**
     * Cifra la chiave privata in chiaro con AES-256-GCM usando un IV casuale a 96 bit
     * e un tag di autenticazione a 128 bit. Il risultato Base64 contiene [IV || ciphertext+tag].
     */
    public String encryptPrivateKey(String privateKeyHex) {
        return cifra(privateKeyHex);
    }

    /**
     * Cifra il secret TOTP con lo stesso schema delle chiavi private: chi legge il database non può generare codici 2FA.
     */
    public String encryptTotpSecret(String totpSecret) {
        return cifra(totpSecret);
    }

    /**
     * Decifra il secret TOTP per la sola verifica del codice; il valore in chiaro non va mai salvato o loggato.
     */
    public String decryptTotpSecret(String encryptedTotpSecret) {
        return decifra(encryptedTotpSecret);
    }

    private String cifra(String testoInChiaro) {
        if (testoInChiaro == null || testoInChiaro.isBlank()) {
            throw new IllegalArgumentException("Il valore da cifrare non può essere vuoto");
        }
        try {
            SecretKey masterKey = resolveMasterKey();
            byte[] iv = new byte[GCM_IV_LENGTH_BYTES];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(AES_GCM_ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, masterKey, new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv));
            byte[] cipherText = cipher.doFinal(testoInChiaro.getBytes(StandardCharsets.UTF_8));

            byte[] combined = new byte[iv.length + cipherText.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(cipherText, 0, combined, iv.length, cipherText.length);
            return Base64.getEncoder().encodeToString(combined);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Errore durante la cifratura AES-256-GCM", e);
        }
    }

    /**
     * Decifra la chiave privata cifrata (metodo interno per la firma delle transazioni nel Blocco 3).
     * Il valore restituito non deve mai essere salvato o loggato in chiaro.
     */
    public String decryptPrivateKey(String encryptedPrivateKey) {
        return decifra(encryptedPrivateKey);
    }

    private String decifra(String valoreCifrato) {
        if (valoreCifrato == null || valoreCifrato.isBlank()) {
            throw new IllegalArgumentException("Il valore cifrato non può essere vuoto");
        }
        try {
            byte[] combined = Base64.getDecoder().decode(valoreCifrato.trim());
            if (combined.length <= GCM_IV_LENGTH_BYTES) {
                throw new IllegalArgumentException("Payload cifrato non valido");
            }

            byte[] iv = new byte[GCM_IV_LENGTH_BYTES];
            byte[] cipherText = new byte[combined.length - GCM_IV_LENGTH_BYTES];
            System.arraycopy(combined, 0, iv, 0, GCM_IV_LENGTH_BYTES);
            System.arraycopy(combined, GCM_IV_LENGTH_BYTES, cipherText, 0, cipherText.length);

            SecretKey masterKey = resolveMasterKey();
            Cipher cipher = Cipher.getInstance(AES_GCM_ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, masterKey, new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv));
            byte[] plainBytes = cipher.doFinal(cipherText);
            return new String(plainBytes, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Impossibile decifrare: chiave master errata o dato alterato", e);
        }
    }

    private SecretKey resolveMasterKey() {
        if (masterKeyBase64 == null || masterKeyBase64.isBlank() || masterKeyBase64.startsWith("SOSTITUISCI")) {
            throw new IllegalStateException("Chiave master KMS non configurata (cheesechain.kms.master-key)");
        }
        byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(masterKeyBase64.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("La chiave master KMS deve essere codificata in Base64 valido", e);
        }
        if (keyBytes.length != AES_KEY_LENGTH_BYTES) {
            throw new IllegalStateException("La chiave master KMS deve essere esattamente di 32 byte (256 bit)");
        }
        return new SecretKeySpec(keyBytes, "AES");
    }

    /**
     * Risultato della generazione del wallet custodial dedicato al caseificio.
     */
    public record CustodialWallet(String walletAddress, String encryptedPrivateKey) {
    }
}
