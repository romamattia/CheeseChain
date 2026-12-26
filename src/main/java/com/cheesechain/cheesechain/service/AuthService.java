package com.cheesechain.cheesechain.service;

import com.cheesechain.cheesechain.dto.LoginRequest;
import com.cheesechain.cheesechain.dto.LoginResponse;
import com.cheesechain.cheesechain.dto.RegisterRequest;
import com.cheesechain.cheesechain.dto.RegisterResponse;
import com.cheesechain.cheesechain.exception.EmailAlreadyExistsException;
import com.cheesechain.cheesechain.exception.InvalidCredentialsException;
import com.cheesechain.cheesechain.exception.PartitaIvaAlreadyExistsException;
import com.cheesechain.cheesechain.model.Caseificio;
import com.cheesechain.cheesechain.model.PianoSaaS;
import com.cheesechain.cheesechain.repository.CaseificioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Servizio applicativo per registrazione e autenticazione B2B con 2FA TOTP e JWT (FR-U1).
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final CaseificioRepository caseificioRepository;
    private final PasswordEncoder passwordEncoder;
    private final KmsService kmsService;
    private final TotpService totpService;
    private final DueFattoriService dueFattoriService;
    private final QrCodeService qrCodeService;
    private final JwtService jwtService;
    private final AuditLogService auditLogService;

    /**
     * Registra un nuovo caseificio generando wallet custodial cifrato e secret TOTP.
     */
    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (caseificioRepository.existsByEmail(normalizedEmail)) {
            throw new EmailAlreadyExistsException("Esiste già un caseificio registrato con l'email: " + normalizedEmail);
        }

        String partitaIva = trimToNull(request.partitaIva());
        if (partitaIva != null && caseificioRepository.existsByPartitaIva(partitaIva)) {
            throw new PartitaIvaAlreadyExistsException("Esiste già un caseificio registrato con questa partita IVA");
        }

        KmsService.CustodialWallet wallet = kmsService.generateCustodialWallet();
        String totpSecret = totpService.generateSecret();
        String totpUri = totpService.buildOtpAuthUri(normalizedEmail, totpSecret);
        String totpQrBase64 = qrCodeService.generaQrCodeBase64(totpUri);

        Caseificio caseificio = Caseificio.builder()
                .ragioneSociale(request.ragioneSociale().trim())
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(request.password()))
                .partitaIva(partitaIva)
                .localita(trimToNull(request.localita()))
                .pianoSaas(PianoSaaS.BASE)
                .totpSecret(kmsService.encryptTotpSecret(totpSecret))
                .totpEnabled(true)
                .walletAddress(wallet.walletAddress())
                .encryptedPrivateKey(wallet.encryptedPrivateKey())
                .build();

        Caseificio saved = caseificioRepository.save(caseificio);
        auditLogService.registraEvento(saved.getId(), "REGISTER", "SUCCESS", saved.getWalletAddress());

        return new RegisterResponse(
                saved.getId(),
                saved.getRagioneSociale(),
                saved.getEmail(),
                saved.getPartitaIva(),
                saved.getLocalita(),
                saved.getPianoSaas(),
                saved.getWalletAddress(),
                totpSecret,
                totpUri,
                totpQrBase64
        );
    }

    /**
     * Verifica email, password BCrypt e codice 2FA TOTP; registra l'esito in AuditLog e rilascia JWT.
     */
    public LoginResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        Caseificio caseificio = caseificioRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new InvalidCredentialsException("Credenziali o codice 2FA TOTP non validi"));

        if (!passwordEncoder.matches(request.password(), caseificio.getPasswordHash())) {
            auditLogService.registraEvento(
                    caseificio.getId(),
                    "LOGIN_PASSWORD_FAIL",
                    "FAILURE",
                    caseificio.getWalletAddress()
            );
            throw new InvalidCredentialsException("Credenziali o codice 2FA TOTP non validi");
        }

        dueFattoriService.verificaCodice(
                caseificio.getId(), request.totpCode(), DueFattoriService.LOGIN_FALLITO, null);

        auditLogService.registraEvento(
                caseificio.getId(),
                "LOGIN_2FA_OK",
                "SUCCESS",
                caseificio.getWalletAddress()
        );

        String token = jwtService.generateToken(caseificio);
        return new LoginResponse(
                token,
                "Bearer",
                jwtService.getExpirationMs(),
                caseificio.getId(),
                caseificio.getRagioneSociale(),
                caseificio.getEmail(),
                caseificio.getWalletAddress(),
                caseificio.getPianoSaas()
        );
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
