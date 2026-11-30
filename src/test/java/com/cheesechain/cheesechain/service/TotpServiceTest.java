package com.cheesechain.cheesechain.service;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class TotpServiceTest {

    private final TotpService totpService = new TotpService();

    @Test
    void generaSecretBase32EOtpAuthUriValido() {
        String secret1 = totpService.generateSecret();
        String secret2 = totpService.generateSecret();

        assertThat(secret1).hasSize(32).matches("[A-Z2-7]{32}");
        assertThat(secret2).hasSize(32).matches("[A-Z2-7]{32}");
        assertThat(secret1).isNotEqualTo(secret2);

        String uri = totpService.buildOtpAuthUri("mario@caseificio.it", secret1);
        assertThat(uri).isEqualTo(
                "otpauth://totp/CheeseChain:mario@caseificio.it?secret=" + secret1 + "&issuer=CheeseChain"
        );
    }

    @Test
    void verificaVettoreRfc6238Sha1() {
        // Segreto ASCII "12345678901234567890" in Base32 (RFC 6238 Appendice B, 8 cifre = 94287082 -> 6 cifre = 287082)
        String rfcSecretBase32 = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";
        Instant t59 = Instant.ofEpochSecond(59);

        String code = totpService.generateCodeAt(rfcSecretBase32, t59);
        assertThat(code).isEqualTo("287082");
        assertThat(totpService.verifyCodeAt(rfcSecretBase32, "287082", t59)).isTrue();
    }

    @Test
    void accettaTolleranzaPiuOMenoUnoStepERifiutaCodiciFuoriFinestraOErrati() {
        String secret = totpService.generateSecret();
        Instant now = Instant.ofEpochSecond(1_700_000_000L);

        String codeCurrent = totpService.generateCodeAt(secret, now);
        String codePrev1 = totpService.generateCodeAt(secret, now.minusSeconds(30));
        String codeNext1 = totpService.generateCodeAt(secret, now.plusSeconds(30));
        String codePrev2 = totpService.generateCodeAt(secret, now.minusSeconds(60));
        String codeNext2 = totpService.generateCodeAt(secret, now.plusSeconds(60));

        assertThat(totpService.verifyCodeAt(secret, codeCurrent, now)).isTrue();
        assertThat(totpService.verifyCodeAt(secret, codePrev1, now)).isTrue();
        assertThat(totpService.verifyCodeAt(secret, codeNext1, now)).isTrue();

        assertThat(totpService.verifyCodeAt(secret, codePrev2, now)).isFalse();
        assertThat(totpService.verifyCodeAt(secret, codeNext2, now)).isFalse();
        assertThat(totpService.verifyCodeAt(secret, "abcdef", now)).isFalse();
        assertThat(totpService.verifyCodeAt(secret, "123", now)).isFalse();
        assertThat(totpService.verifyCodeAt(secret, null, now)).isFalse();
    }
}
