package com.cheesechain.cheesechain.service;

import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;

/**
 * Servizio TOTP standard RFC 6238 (HMAC-SHA1, 6 cifre, finestra 30s, tolleranza ±1 step)
 * implementato interamente con le API crittografiche standard Java (NFR-S3).
 */
@Service
public class TotpService {

    private static final String HMAC_SHA1_ALGORITHM = "HmacSHA1";
    private static final String BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final int SECRET_SIZE_BYTES = 20;
    private static final long TIME_STEP_SECONDS = 30L;
    private static final int CODE_DIGITS = 6;
    private static final int WINDOW_TOLERANCE_STEPS = 1;
    private static final String ISSUER = "CheeseChain";

    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Genera un secret Base32 univoco da 160 bit (32 caratteri Base32) per Google Authenticator.
     */
    public String generateSecret() {
        byte[] randomBytes = new byte[SECRET_SIZE_BYTES];
        secureRandom.nextBytes(randomBytes);
        return encodeBase32(randomBytes);
    }

    /**
     * Costruisce l'URI otpauth standard per la configurazione su Google Authenticator.
     */
    public String buildOtpAuthUri(String email, String secret) {
        return "otpauth://totp/" + ISSUER + ":" + email
                + "?secret=" + secret
                + "&issuer=" + ISSUER;
    }

    /**
     * Genera il codice TOTP a 6 cifre valido nell'istante corrente.
     */
    public String generateCurrentCode(String secret) {
        return generateCodeAt(secret, Instant.now());
    }

    /**
     * Genera il codice TOTP a 6 cifre per un istante temporale specifico.
     */
    public String generateCodeAt(String secret, Instant instant) {
        byte[] keyBytes = decodeBase32(secret);
        long step = instant.getEpochSecond() / TIME_STEP_SECONDS;
        return generateCodeForStep(keyBytes, step);
    }

    /**
     * Verifica che il codice a 6 cifre corrisponda al secret TOTP entro la finestra di tolleranza ±1 step (±30s).
     */
    public boolean verifyCode(String secret, String code) {
        return verifyCodeAt(secret, code, Instant.now());
    }

    /**
     * Verifica il codice TOTP rispetto a un istante temporale specifico (con tolleranza ±1 step).
     */
    public boolean verifyCodeAt(String secret, String code, Instant instant) {
        if (secret == null || secret.isBlank() || code == null) {
            return false;
        }
        String normalizedCode = code.trim();
        if (!normalizedCode.matches("\\d{" + CODE_DIGITS + "}")) {
            return false;
        }

        byte[] keyBytes;
        try {
            keyBytes = decodeBase32(secret);
        } catch (IllegalArgumentException e) {
            return false;
        }

        long currentStep = instant.getEpochSecond() / TIME_STEP_SECONDS;
        byte[] providedBytes = normalizedCode.getBytes(StandardCharsets.UTF_8);

        for (int offset = -WINDOW_TOLERANCE_STEPS; offset <= WINDOW_TOLERANCE_STEPS; offset++) {
            String candidate = generateCodeForStep(keyBytes, currentStep + offset);
            if (MessageDigest.isEqual(candidate.getBytes(StandardCharsets.UTF_8), providedBytes)) {
                return true;
            }
        }
        return false;
    }

    private String generateCodeForStep(byte[] keyBytes, long step) {
        try {
            byte[] counterBytes = ByteBuffer.allocate(8).putLong(step).array();
            Mac mac = Mac.getInstance(HMAC_SHA1_ALGORITHM);
            mac.init(new SecretKeySpec(keyBytes, HMAC_SHA1_ALGORITHM));
            byte[] hmac = mac.doFinal(counterBytes);

            int offset = hmac[hmac.length - 1] & 0x0F;
            int binary = ((hmac[offset] & 0x7F) << 24)
                    | ((hmac[offset + 1] & 0xFF) << 16)
                    | ((hmac[offset + 2] & 0xFF) << 8)
                    | (hmac[offset + 3] & 0xFF);

            int otp = binary % 1_000_000;
            return String.format("%0" + CODE_DIGITS + "d", otp);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Errore nel calcolo del codice TOTP HMAC-SHA1", e);
        }
    }

    private String encodeBase32(byte[] data) {
        StringBuilder result = new StringBuilder((data.length * 8 + 4) / 5);
        int buffer = 0;
        int bitsLeft = 0;

        for (byte b : data) {
            buffer = (buffer << 8) | (b & 0xFF);
            bitsLeft += 8;
            while (bitsLeft >= 5) {
                int index = (buffer >> (bitsLeft - 5)) & 0x1F;
                result.append(BASE32_ALPHABET.charAt(index));
                bitsLeft -= 5;
            }
        }

        if (bitsLeft > 0) {
            int index = (buffer << (5 - bitsLeft)) & 0x1F;
            result.append(BASE32_ALPHABET.charAt(index));
        }

        return result.toString();
    }

    private byte[] decodeBase32(String base32) {
        String sanitized = base32.trim()
                .replace("=", "")
                .replace(" ", "")
                .toUpperCase(Locale.ROOT);
        if (sanitized.isEmpty()) {
            throw new IllegalArgumentException("Secret Base32 vuoto");
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int buffer = 0;
        int bitsLeft = 0;

        for (int i = 0; i < sanitized.length(); i++) {
            char c = sanitized.charAt(i);
            int val = BASE32_ALPHABET.indexOf(c);
            if (val < 0) {
                throw new IllegalArgumentException("Carattere Base32 non valido nel secret TOTP");
            }
            buffer = (buffer << 5) | val;
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                out.write((buffer >> (bitsLeft - 8)) & 0xFF);
                bitsLeft -= 8;
            }
        }

        return out.toByteArray();
    }
}
