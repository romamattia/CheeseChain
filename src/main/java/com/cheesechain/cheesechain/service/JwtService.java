package com.cheesechain.cheesechain.service;

import com.cheesechain.cheesechain.model.Caseificio;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

/**
 * Servizio per generazione e validazione dei token JWT firmati con HMAC-SHA256 (FR-U1).
 */
@Service
public class JwtService {

    private static final int MIN_KEY_BYTES = 32;

    private final String jwtSecret;
    private final long expirationMs;

    @Autowired
    public JwtService(@Value("${cheesechain.jwt.secret:}") String jwtSecret,
                      @Value("${cheesechain.jwt.expiration-ms:86400000}") long expirationMs) {
        this.jwtSecret = jwtSecret;
        this.expirationMs = expirationMs;
    }

    /** Controlla il segreto JWT all'avvio: meglio non partire che fallire al primo login. */
    @PostConstruct
    void validaSegreto() {
        resolveSigningKey();
    }

    /**
     * Genera un token JWT per il caseificio autenticato con email come subject.
     */
    public String generateToken(Caseificio caseificio) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(caseificio.getEmail())
                .claim("caseificioId", caseificio.getId())
                .claim("ragioneSociale", caseificio.getRagioneSociale())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(expirationMs)))
                .signWith(resolveSigningKey())
                .compact();
    }

    public long getExpirationMs() {
        return expirationMs;
    }

    public String extractEmail(String token) {
        return extractAllClaims(token).getSubject();
    }

    public boolean isTokenValid(String token, String expectedEmail) {
        Claims claims = extractAllClaims(token);
        String subject = claims.getSubject();
        Date expiration = claims.getExpiration();
        return subject != null
                && subject.equalsIgnoreCase(expectedEmail)
                && expiration != null
                && expiration.after(new Date());
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(resolveSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private SecretKey resolveSigningKey() {
        if (jwtSecret == null || jwtSecret.isBlank() || jwtSecret.startsWith("SOSTITUISCI")) {
            throw new IllegalStateException("Segreto JWT non configurato (cheesechain.jwt.secret)");
        }
        String trimmed = jwtSecret.trim();
        byte[] keyBytes;
        try {
            byte[] decoded = Base64.getDecoder().decode(trimmed);
            keyBytes = decoded.length >= MIN_KEY_BYTES
                    ? decoded
                    : trimmed.getBytes(StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ignored) {
            keyBytes = trimmed.getBytes(StandardCharsets.UTF_8);
        }
        if (keyBytes.length < MIN_KEY_BYTES) {
            throw new IllegalStateException("Il segreto JWT deve avere almeno 32 byte (256 bit)");
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
