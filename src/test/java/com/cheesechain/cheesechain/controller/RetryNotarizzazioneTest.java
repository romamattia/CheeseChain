package com.cheesechain.cheesechain.controller;

import com.cheesechain.cheesechain.dto.RetryLottoRequest;
import com.cheesechain.cheesechain.model.Lotto;
import com.cheesechain.cheesechain.model.StatoNotarizzazione;
import com.cheesechain.cheesechain.support.IntegrationTestBase;
import com.cheesechain.cheesechain.support.RegistroFinto;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Retry protetto da 2FA e riallineamento tra database e blockchain (S5, S9, B3, B4, B9). */
class RetryNotarizzazioneTest extends IntegrationTestBase {

    @Test
    void s5_retrySenzaOtpOConOtpErratoNonInviaTransazioni() throws Exception {
        Sessione sessione = registraELogin("s5@caseificio.it");
        lottoInAttesa(sessione, "LOTTO-S5");

        esegui(post("/api/lotti/LOTTO-S5/retry"),
                sessione, null).andExpect(status().isBadRequest());
        postJson("/api/lotti/LOTTO-S5/retry", sessione, Map.of()).andExpect(status().isBadRequest());
        String sbagliato = otp(sessione).equals("000000") ? "999999" : "000000";
        postJson("/api/lotti/LOTTO-S5/retry", sessione, new RetryLottoRequest(sbagliato))
                .andExpect(status().isUnauthorized());

        assertThat(registro.invii).hasValue(0);
        assertThat(auditLogRepository.findByCaseificioIdOrderByTimestampDescIdDesc(sessione.id()).get(0).getAzione())
                .isEqualTo("NOTARIZE_2FA_FAIL");

        retry(sessione, "LOTTO-S5").andExpect(status().isOk()).andExpect(jsonPath("$.stato").value("NOTARIZED"));
        assertThat(registro.invii).hasValue(1);
    }

    @Test
    void b3_transazioneMinataDopoIlTimeoutVieneRiconosciutaSenzaReinvio() throws Exception {
        Sessione sessione = registraELogin("b3@caseificio.it");
        usaReal();
        registro.timeoutDopoInvio = true;

        creaLotto(sessione, "LOTTO-B3")
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.stato").value("PENDING_ONCHAIN"))
                .andExpect(jsonPath("$.txHash").value(RegistroFinto.TX_HASH));
        // Il consumatore vede già l'esito corretto, perché la verifica legge la blockchain
        verifica("LOTTO-B3").andExpect(jsonPath("$.statoVerifica").value("AUTHENTIC"));

        retry(sessione, "LOTTO-B3")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stato").value("NOTARIZED"))
                .andExpect(jsonPath("$.txHash").value(RegistroFinto.TX_HASH))
                .andExpect(jsonPath("$.gasUsed").value(88_000))
                .andExpect(jsonPath("$.gasCostEur").value(0.528)); // 88.000 gas x 2 gwei x 3000 EUR
        assertThat(registro.invii).hasValue(1);
    }

    @Test
    void b3_transazioneAncoraInCodaNonVieneInviataDueVolte() throws Exception {
        Sessione sessione = registraELogin("b3coda@caseificio.it");
        usaReal();
        registro.transazioneInCoda = true;

        creaLotto(sessione, "LOTTO-CODA").andExpect(status().isAccepted());
        retry(sessione, "LOTTO-CODA")
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.stato").value("PENDING_ONCHAIN"));

        assertThat(registro.invii).hasValue(1);
    }

    @Test
    void b3_recordDiversoSuBlockchainPortaAFailed() throws Exception {
        Sessione sessione = registraELogin("b3diverso@caseificio.it");
        lottoInAttesa(sessione, "LOTTO-DIVERSO");
        registro.scriviRecord(sessione.wallet(), "LOTTO-DIVERSO", "f".repeat(64), sessione.wallet());

        retry(sessione, "LOTTO-DIVERSO")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.stato").value("FAILED"));

        Lotto lotto = lottoRepository.findByCodiceLotto("LOTTO-DIVERSO").orElseThrow();
        assertThat(lotto.getStato()).isEqualTo(StatoNotarizzazione.FAILED);
        assertThat(registro.invii).hasValue(0);
    }

    @Test
    void b4_qrDisponibileSoloDopoLaNotarizzazione() throws Exception {
        Sessione sessione = registraELogin("b4@caseificio.it");
        lottoInAttesa(sessione, "LOTTO-B4");

        esegui(get("/api/lotti/LOTTO-B4/qr"), sessione, null).andExpect(status().isConflict());
        retry(sessione, "LOTTO-B4").andExpect(status().isOk());
        esegui(get("/api/lotti/LOTTO-B4/qr"), sessione, null).andExpect(status().isOk());
    }

    @Test
    void b9_inRealIlCostoDerivaDallaRicevutaInMockDallaStima() throws Exception {
        Sessione sessione = registraELogin("b9@caseificio.it");
        creaLotto(sessione, "LOTTO-MOCK")
                .andExpect(jsonPath("$.gasUsed").value(90_000))
                .andExpect(jsonPath("$.gasCostEur").value(0.003));
        mockMvc.perform(get("/api/public/info")).andExpect(jsonPath("$.networkMode").value("mock"));

        usaReal();
        creaLotto(sessione, "LOTTO-REAL")
                .andExpect(jsonPath("$.gasUsed").value(88_000))
                .andExpect(jsonPath("$.gasCostEur").value(0.528));
        mockMvc.perform(get("/api/public/info")).andExpect(jsonPath("$.networkMode").value("real"));
    }

    @Test
    void s9_ilCodiceOccupatoDaUnAltroIndirizzoNonBloccaIlProduttore() throws Exception {
        Sessione sessione = registraELogin("s9@caseificio.it");
        usaReal();
        String estraneo = "0x2222222222222222222222222222222222222222";
        registro.scriviRecord(estraneo, "LOTTO-S9", "e".repeat(64), estraneo);

        creaLotto(sessione, "LOTTO-S9").andExpect(status().isCreated());
        verifica("LOTTO-S9").andExpect(jsonPath("$.statoVerifica").value("AUTHENTIC"));
    }

    /** Crea un lotto con il nodo spento, poi riaccende il nodo. */
    private void lottoInAttesa(Sessione sessione, String codice) throws Exception {
        usaReal();
        registro.offline = true;
        creaLotto(sessione, codice).andExpect(status().isAccepted());
        registro.offline = false;
    }

    private ResultActions retry(Sessione sessione, String codice) throws Exception {
        return postJson("/api/lotti/" + codice + "/retry", sessione, new RetryLottoRequest(otp(sessione)));
    }
}
