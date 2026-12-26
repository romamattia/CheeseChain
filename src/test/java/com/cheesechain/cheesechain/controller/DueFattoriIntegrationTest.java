package com.cheesechain.cheesechain.controller;

import com.cheesechain.cheesechain.dto.LoginRequest;
import com.cheesechain.cheesechain.model.AuditLog;
import com.cheesechain.cheesechain.model.Caseificio;
import com.cheesechain.cheesechain.service.KmsService;
import com.cheesechain.cheesechain.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** OTP monouso, blocco dei tentativi, secret cifrato e audit immutabile (S6, S7, S8, D2). */
class DueFattoriIntegrationTest extends IntegrationTestBase {

    @Autowired
    private KmsService kmsService;

    @Test
    void s6_unCodiceOtpValeUnaSolaVolta() throws Exception {
        Sessione sessione = registraELogin("s6@caseificio.it");
        String codice = otp(sessione);

        postJson("/api/lotti", sessione, corpoLotto("LOTTO-S6-A", codice)).andExpect(status().isCreated());
        postJson("/api/lotti", sessione, corpoLotto("LOTTO-S6-B", codice))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(containsString("già utilizzato")));
        postJson("/api/auth/login", null, new LoginRequest(sessione.email(), PASSWORD, codice))
                .andExpect(status().isUnauthorized());

        assertThat(lottoRepository.existsByCodiceLotto("LOTTO-S6-B")).isFalse();
        creaLotto(sessione, "LOTTO-S6-B").andExpect(status().isCreated());
    }

    @Test
    void s6_loStessoCodiceInviatoInParalleloPassaUnaVoltaSola() throws Exception {
        Sessione sessione = registraELogin("s6parallelo@caseificio.it");
        String codice = otp(sessione);

        List<Callable<Integer>> richieste = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            String codiceLotto = "LOTTO-PAR-" + i;
            richieste.add(() -> postJson("/api/lotti", sessione, corpoLotto(codiceLotto, codice))
                    .andReturn().getResponse().getStatus());
        }
        List<Integer> stati = eseguiInsieme(richieste);

        assertThat(stati).containsOnlyOnce(201);
        assertThat(stati).filteredOn(stato -> stato == 401).hasSize(5);
    }

    @Test
    void s7_dopoCinqueOtpErratiLaVerificaSiBloccaPerQuindiciMinuti() throws Exception {
        Sessione sessione = registraELogin("s7@caseificio.it");
        String sbagliato = otp(sessione).equals("000000") ? "999999" : "000000";

        for (int i = 0; i < 5; i++) {
            postJson("/api/lotti", sessione, corpoLotto("LOTTO-S7", sbagliato)).andExpect(status().isUnauthorized());
        }
        // Bloccato anche con il codice giusto, sia per i lotti sia per il login
        creaLotto(sessione, "LOTTO-S7").andExpect(status().isTooManyRequests());
        postJson("/api/auth/login", null, new LoginRequest(sessione.email(), PASSWORD, otp(sessione)))
                .andExpect(status().isTooManyRequests());

        orologio.avanza(Duration.ofMinutes(16));
        creaLotto(sessione, "LOTTO-S7").andExpect(status().isCreated());
    }

    @Test
    void s7_lePasswordErrateNonBloccanoLaSecondaVerifica() throws Exception {
        Sessione sessione = registraELogin("s7password@caseificio.it");
        for (int i = 0; i < 6; i++) {
            postJson("/api/auth/login", null, new LoginRequest(sessione.email(), "PasswordErrata!", "000000"))
                    .andExpect(status().isUnauthorized());
        }

        assertThat(auditLogRepository.findByCaseificioIdOrderByTimestampDescIdDesc(sessione.id()).get(0).getAzione())
                .isEqualTo("LOGIN_PASSWORD_FAIL");
        postJson("/api/auth/login", null, new LoginRequest(sessione.email(), PASSWORD, otp(sessione)))
                .andExpect(status().isOk());
    }

    @Test
    void s8_ilSecretTotpNelDatabaseECifrato() throws Exception {
        Sessione sessione = registraELogin("s8@caseificio.it");
        Caseificio salvato = caseificioRepository.findById(sessione.id()).orElseThrow();

        assertThat(salvato.getTotpSecret()).isNotEqualTo(sessione.totpSecret()).doesNotContain(sessione.totpSecret());
        assertThat(kmsService.decryptTotpSecret(salvato.getTotpSecret())).isEqualTo(sessione.totpSecret());
    }

    @Test
    void d2_unEventoDiAuditSalvatoNonSiPuoModificare() throws Exception {
        Sessione sessione = registraELogin("d2@caseificio.it");
        AuditLog evento = auditLogRepository.findByCaseificioIdOrderByTimestampDescIdDesc(sessione.id()).get(0);
        String azioneOriginale = evento.getAzione();

        assertThat(AuditLog.class.getMethods()).noneMatch(metodo -> metodo.getName().startsWith("set"));

        // Anche forzando il campo via reflection, Hibernate non scrive la modifica
        ReflectionTestUtils.setField(evento, "azione", "MANOMESSO");
        auditLogRepository.saveAndFlush(evento);
        assertThat(auditLogRepository.findById(evento.getId()).orElseThrow().getAzione()).isEqualTo(azioneOriginale);
    }
}
