package com.cheesechain.cheesechain.controller;

import com.cheesechain.cheesechain.dto.UpdatePianoRequest;
import com.cheesechain.cheesechain.model.AuditLog;
import com.cheesechain.cheesechain.model.PianoSaaS;
import com.cheesechain.cheesechain.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Validazione, concorrenza, errori HTTP ed export dell'audit (B5, B6, B7, D9). */
class RobustezzaIntegrationTest extends IntegrationTestBase {

    @ParameterizedTest
    @ValueSource(strings = {"LOT/2026/01", "LOTTO 1", "..", "LOTTO?x=1", "LOTTO#1", "<b>"})
    void b5_codiciCheRomperebberoLUrlSonoRifiutati(String codice) throws Exception {
        Sessione sessione = registraELogin("b5@caseificio.it");

        creaLotto(sessione, codice)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.codiceLotto").isNotEmpty());
    }

    @Test
    void b6_stessoCodiceDaCaseificiDiversiNelloStessoIstante() throws Exception {
        List<Sessione> sessioni = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            sessioni.add(registraELogin("b6codice" + i + "@caseificio.it"));
        }
        orologio.avanza(Duration.ofSeconds(30));

        List<Callable<Integer>> richieste = new ArrayList<>();
        for (Sessione sessione : sessioni) {
            String codiceOtp = totpService.generateCodeAt(sessione.totpSecret(), orologio.instant());
            richieste.add(() -> postJson("/api/lotti", sessione, corpoLotto("LOTTO-CONTESO", codiceOtp))
                    .andReturn().getResponse().getStatus());
        }

        List<Integer> stati = eseguiInsieme(richieste);
        assertThat(stati).containsOnlyOnce(201);
        assertThat(stati).filteredOn(stato -> stato == 409).hasSize(5);
    }

    @Test
    void b7_erroriDelClientNonDiventanoErrori500() throws Exception {
        Sessione sessione = registraELogin("b7@caseificio.it");

        esegui(get("/api/report/mensile?mese=abc"), sessione, null).andExpect(status().isBadRequest());
        esegui(delete("/api/lotti"), sessione, null).andExpect(status().isMethodNotAllowed());
        esegui(get("/api/inesistente"), sessione, null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @ParameterizedTest
    @EnumSource(value = PianoSaaS.class, names = {"BASE", "PRO"})
    void d9_exportAuditVietatoAiPianiBaseEPro(PianoSaaS piano) throws Exception {
        Sessione sessione = registraELogin("d9no@caseificio.it");
        impostaPiano(sessione, piano);

        esegui(get("/api/audit/export"), sessione, null)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(containsString("CONSORZIO")));
    }

    @Test
    void d9_exportAuditInCsvPerIlPianoConsorzio() throws Exception {
        Sessione sessione = registraELogin("d9@caseificio.it");
        Sessione altro = registraELogin("d9altro@caseificio.it");
        impostaPiano(sessione, PianoSaaS.CONSORZIO);
        creaLotto(sessione, "LOTTO-D9").andExpect(status().isCreated());
        creaLotto(altro, "LOTTO-ALTRUI").andExpect(status().isCreated());
        auditLogRepository.save(AuditLog.builder()
                .caseificioId(sessione.id()).azione("PROVA").esito("SUCCESS").codiceLotto("=1+1;\"x\"").build());

        byte[] corpo = esegui(get("/api/audit/export"), sessione, null)
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("text/csv")))
                .andExpect(header().string("Content-Disposition", containsString("cheesechain-audit.csv")))
                .andReturn().getResponse().getContentAsByteArray();
        String csv = new String(corpo, StandardCharsets.UTF_8);

        assertThat(csv).startsWith("\uFEFF\"Timestamp\";\"Azione\"")
                .contains("NOTARIZE_AUTHORIZED").contains("LOTTO-D9")
                .contains("\"'=1+1;\"\"x\"\"\"")
                .doesNotContain("LOTTO-ALTRUI");
        esegui(get("/api/audit/export"), null, null).andExpect(status().isUnauthorized());
    }

    private void impostaPiano(Sessione sessione, PianoSaaS piano) throws Exception {
        esegui(put("/api/caseificio/piano"), sessione, new UpdatePianoRequest(piano)).andExpect(status().isOk());
    }
}
